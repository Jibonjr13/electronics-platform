package com.electronics.backend.controller;

import com.electronics.backend.entity.AppNotification;
import com.electronics.backend.entity.NotificationPreference;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.AppNotificationRepository;
import com.electronics.backend.repository.NotificationPreferenceRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AppNotificationControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired AppNotificationRepository notifications;
    @Autowired NotificationPreferenceRepository preferences;
    @Autowired EntityManager entityManager;

    private User createCustomer() {
        Role role = roles.findByName("CUSTOMER").orElseThrow();
        User user = new User();
        user.setName("Notification Integration Test");
        user.setEmail("notification-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("not-used-in-this-test");
        user.setUsername("notif_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(role)));
        return users.saveAndFlush(user);
    }

    private AppNotification createNotification(User recipient, String title) {
        AppNotification notification = new AppNotification();
        notification.setRecipient(recipient);
        notification.setType("ORDER_UPDATE");
        notification.setTitle(title);
        notification.setMessage("Integration test notification");
        notification.setTargetUrl("/orders/123");
        notification.setVisibleInApp(true);
        return notifications.saveAndFlush(notification);
    }

    @Test
    void listEndpointReturnsOnlyCurrentUsersNotifications() throws Exception {
        User first = createCustomer();
        User second = createCustomer();
        AppNotification own = createNotification(first, "My notification");
        createNotification(second, "Other user's notification");

        mockMvc.perform(get("/api/notifications")
                .with(jwt().jwt(token -> token.subject(first.getEmail()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(own.getId()))
            .andExpect(jsonPath("$.content[0].title").value("My notification"));
    }

    @Test
    void unreadCountAndReadUnreadEndpointsWork() throws Exception {
        User user = createCustomer();
        AppNotification notification = createNotification(user, "Unread item");

        mockMvc.perform(get("/api/notifications/unread-count")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(1));

        mockMvc.perform(put("/api/notifications/" + notification.getId() + "/read")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(0));

        mockMvc.perform(put("/api/notifications/" + notification.getId() + "/unread")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void userCannotMarkAnotherUsersNotificationRead() throws Exception {
        User owner = createCustomer();
        User other = createCustomer();
        AppNotification notification = createNotification(owner, "Private item");

        mockMvc.perform(put("/api/notifications/" + notification.getId() + "/read")
                .with(jwt().jwt(token -> token.subject(other.getEmail()))))
            .andExpect(status().isNotFound());

        assertNull(notifications.findById(notification.getId()).orElseThrow().getReadAt());
    }

    @Test
    void readAllMarksOnlyCurrentUsersNotificationsRead() throws Exception {
        User first = createCustomer();
        User second = createCustomer();
        AppNotification firstItem = createNotification(first, "First item");
        AppNotification secondItem = createNotification(second, "Second item");

        mockMvc.perform(put("/api/notifications/read-all")
                .with(jwt().jwt(token -> token.subject(first.getEmail()))))
            .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        assertNotNull(notifications.findById(firstItem.getId()).orElseThrow().getReadAt());
        assertNull(notifications.findById(secondItem.getId()).orElseThrow().getReadAt());
    }

    @Test
    void deleteEndpointCannotDeleteAnotherUsersNotification() throws Exception {
        User owner = createCustomer();
        User other = createCustomer();
        AppNotification notification = createNotification(owner, "Protected item");

        mockMvc.perform(delete("/api/notifications/" + notification.getId())
                .with(jwt().jwt(token -> token.subject(other.getEmail()))))
            .andExpect(status().isNotFound());

        assertTrue(notifications.existsById(notification.getId()));
    }

    @Test
    void deleteEndpointRemovesOwnNotification() throws Exception {
        User user = createCustomer();
        AppNotification notification = createNotification(user, "Delete me");

        mockMvc.perform(delete("/api/notifications/" + notification.getId())
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isNoContent());

        assertFalse(notifications.existsById(notification.getId()));
    }

    @Test
    void preferencesCanBeUpdatedAndReadBack() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/notifications/preferences")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"inAppEnabled":true,"emailEnabled":false,"orderUpdates":true,
                     "paymentUpdates":false,"shippingUpdates":true,"discussionUpdates":false,
                     "promotions":true,"productPublications":false,"systemAlerts":true}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.emailEnabled").value(false))
            .andExpect(jsonPath("$.paymentUpdates").value(false))
            .andExpect(jsonPath("$.promotions").value(true));

        mockMvc.perform(get("/api/notifications/preferences")
                .with(jwt().jwt(token -> token.subject(user.getEmail()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.emailEnabled").value(false))
            .andExpect(jsonPath("$.promotions").value(true));

        NotificationPreference saved = preferences.findById(user.getId()).orElseThrow();
        assertFalse(saved.isEmailEnabled());
        assertFalse(saved.isPaymentUpdates());
        assertTrue(saved.isPromotions());
    }

    @Test
    void adminPromotionEndpointRejectsNonAdminUser() throws Exception {
        User customer = createCustomer();

        mockMvc.perform(post("/api/admin/notifications/promotions")
                .with(jwt().jwt(token -> token.subject(customer.getEmail()))
                    .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Sale","message":"Special offer","targetUrl":"/deals","campaignId":"campaign-123"}
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminPromotionEndpointRejectsUnsafeShortCampaignId() throws Exception {
        User admin = createAdmin();

        mockMvc.perform(post("/api/admin/notifications/promotions")
                .with(jwt().jwt(token -> token.subject(admin.getEmail()))
                    .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"title":"Sale","message":"Special offer","targetUrl":"/deals","campaignId":"!!"}
                    """))
            .andExpect(status().isBadRequest());
    }

    private User createAdmin() {
        Role role = roles.findByName("ADMIN").orElseThrow();
        User user = new User();
        user.setName("Notification Admin Test");
        user.setEmail("notification-admin-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("not-used-in-this-test");
        user.setUsername("nadmin_" + UUID.randomUUID().toString().replace("-", "").substring(0, 11));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(role)));
        return users.saveAndFlush(user);
    }
}

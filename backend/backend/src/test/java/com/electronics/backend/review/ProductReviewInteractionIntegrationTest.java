
package com.electronics.backend.review;

import com.electronics.backend.entity.*;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.ProductReviewStatus;
import com.electronics.backend.repository.*;
import com.electronics.backend.security.JwtService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductReviewInteractionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private ProductReviewRepository productReviewRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @PersistenceContext
    private EntityManager entityManager;

    // =========================================================
    // TEST FIXTURES
    // =========================================================

    private User createUser(String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();
        user.setName("Interaction Test User");
        user.setEmail(
                "interaction-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(Set.of(role)));

        return userRepository.saveAndFlush(user);
    }

    private UserSession createSession(User user) {

        LocalDateTime now = LocalDateTime.now();

        UserSession session = new UserSession();

        session.setUser(user);
        session.setRefreshTokenHash(
                UUID.randomUUID().toString()
        );
        session.setFamilyId(UUID.randomUUID().toString());
        session.setExpiresAt(now.plusDays(30));
        session.setAbsoluteExpiresAt(now.plusDays(90));
        session.setLastUsedAt(now);

        return userSessionRepository.saveAndFlush(session);
        }

        private String createToken(User user, String role) {

        UserSession session = createSession(user);

        return jwtService.generateAccessToken(
                user.getEmail(),
                List.of(role),
                session.getId(),
                user.getTokenVersion()
        );
    }

    private RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + token);
            return request;
        };
    }

    private Product createProduct() {
        Category category = new Category();
        category.setName("Interaction Category");
        category.setSlug("interaction-category-" + UUID.randomUUID());
        category.setActive(true);
        category = categoryRepository.saveAndFlush(category);

        Brand brand = new Brand();
        brand.setName("Interaction Brand");
        brand.setSlug("interaction-brand-" + UUID.randomUUID());
        brand.setActive(true);
        brand = brandRepository.saveAndFlush(brand);

        Product product = new Product();
        product.setName("Interaction Test Product");
        product.setSlug("interaction-product-" + UUID.randomUUID());
        product.setSku("INTERACTION-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("1000.00"));
        product.setStockQuantity(10);
        product.setCategory(category);
        product.setBrand(brand);
        product.setActive(true);

        return productRepository.saveAndFlush(product);
    }

    private OrderItem createOrderItem(
            User customer,
            Product product
    ) {
        Order order = new Order();

        order.setOrderNumber(
                "RI-" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 12)
        );

        order.setUser(customer);
        order.setSubtotal(new BigDecimal("1000.00"));
        order.setShippingCost(BigDecimal.ZERO);
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("1000.00"));
        order.setCurrency("BDT");
        order.setStatus(OrderStatus.DELIVERED);
        order.setStockDeducted(true);

        order.setShippingFullName(customer.getName());
        order.setShippingPhone("01700000000");
        order.setShippingAddressLine("Test Address");
        order.setShippingCity("Dhaka");
        order.setShippingDistrict("Dhaka");
        order.setShippingCountry("Bangladesh");

        order = orderRepository.saveAndFlush(order);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setProductName(product.getName());
        item.setSku(product.getSku());
        item.setUnitPrice(new BigDecimal("1000.00"));
        item.setQuantity(1);
        item.setLineTotal(new BigDecimal("1000.00"));
        item.setProductDiscountAmount(BigDecimal.ZERO);
        item.setCouponDiscountAmount(BigDecimal.ZERO);
        item.setNetLineTotal(new BigDecimal("1000.00"));

        return orderItemRepository.saveAndFlush(item);
    }

    private ReviewFixture createApprovedReviewFixture() {
        User customer = createUser("CUSTOMER");
        Product product = createProduct();
        OrderItem item = createOrderItem(customer, product);

        ProductReview review = new ProductReview();
        review.setProduct(product);
        review.setUser(customer);
        review.setOrderItem(item);
        review.setRating(5);
        review.setTitle("Excellent product");
        review.setComment("The product quality is very good.");
        review.setStatus(ProductReviewStatus.APPROVED);

        review = productReviewRepository.saveAndFlush(review);

        return new ReviewFixture(
                customer,
                product,
                item,
                review
        );
    }

    private String commentJson(String content, Long parentCommentId) {
        String parentValue = parentCommentId == null
                ? "null"
                : parentCommentId.toString();

        return """
                {
                    "content": "%s",
                    "parentCommentId": %s
                }
                """.formatted(content, parentValue);
    }

    private String updateCommentJson(String content) {
        return """
                {
                    "content": "%s"
                }
                """.formatted(content);
    }

    private Long extractId(String response) {
        Matcher matcher = Pattern.compile(
                "\"id\"\\s*:\\s*(\\d+)"
        ).matcher(response);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Could not extract ID from response: " + response
            );
        }

        return Long.parseLong(matcher.group(1));
    }

    private Long postComment(
            Long productId,
            String content,
            Long parentCommentId,
            String token
    ) throws Exception {

        ResultActions result = mockMvc.perform(
                post(
                        "/api/products/{productId}/discussion",
                        productId
                )
                .with(bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(commentJson(content, parentCommentId))
        );

        String response = result
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return extractId(response);
    }

    // =========================================================
    // DATABASE ASSERTION HELPERS
    // =========================================================

    private int countComments(Long productId) {
        entityManager.flush();

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_review_comments
                WHERE product_id = ?
                """,
                Integer.class,
                productId
        );
    }

    private int countReviewLikes(Long reviewId, Long userId) {
        entityManager.flush();

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_review_likes
                WHERE review_id = ?
                  AND user_id = ?
                """,
                Integer.class,
                reviewId,
                userId
        );
    }

    private int countCommentLikes(Long commentId, Long userId) {
        entityManager.flush();

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_review_comment_likes
                WHERE comment_id = ?
                  AND user_id = ?
                """,
                Integer.class,
                commentId,
                userId
        );
    }

    private record ReviewFixture(
            User customer,
            Product product,
            OrderItem orderItem,
            ProductReview review
    ) {}

    // =========================================================
    // 1. PUBLIC DISCUSSION READING AND NESTED REPLIES
    // =========================================================

    @Test
    void publicUsersShouldReadNestedCommentsWithoutAuthentication()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        User user = createUser("CUSTOMER");
        String token = createToken(user, "CUSTOMER");

        Long parentId = postComment(
                fixture.product().getId(),
                "First comment",
                null,
                token
        );

        Long childId = postComment(
                fixture.product().getId(),
                "Reply to first comment",
                parentId,
                token
        );

        postComment(
                fixture.product().getId(),
                "Reply to the reply",
                childId,
                token
        );

        mockMvc.perform(
                get(
                        "/api/products/{productId}/discussion",
                        fixture.product().getId()
                )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content").value("First comment"))
        .andExpect(
                jsonPath("$[0].replies[0].content")
                        .value("Reply to first comment")
        )
        .andExpect(
                jsonPath("$[0].replies[0].replies[0].content")
                        .value("Reply to the reply")
        );
    }

    // =========================================================
    // 2. ALL AUTHENTICATED ROLES CAN COMMENT
    // =========================================================

    @Test
    void customerAdminAndTechnicianShouldBeAbleToComment()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        List<String> roles = List.of(
                "CUSTOMER",
                "ADMIN",
                "TECHNICIAN"
        );

        for (String role : roles) {
            User user = createUser(role);
            String token = createToken(user, role);

            mockMvc.perform(
                    post(
                            "/api/products/{productId}/discussion",
                            fixture.product().getId()
                    )
                    .with(bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(commentJson(role + " comment", null))
            )
            .andExpect(status().isCreated())
            .andExpect(
                    jsonPath("$.content").value(role + " comment")
            );
        }

        assertThat(countComments(fixture.product().getId()))
                .isEqualTo(3);
    }

    // =========================================================
    // 3. DISCUSSION WORKS WITHOUT ANY REVIEW
    // =========================================================

    @Test
    void discussionShouldWorkWhenProductHasNoReviews()
            throws Exception {

        Product product = createProduct();

        mockMvc.perform(
                get(
                        "/api/products/{productId}/discussion",
                        product.getId()
                )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isArray())
        .andExpect(jsonPath("$.length()").value(0));

        User user = createUser("CUSTOMER");
        String token = createToken(user, "CUSTOMER");

        postComment(
                product.getId(),
                "Discussion without a review",
                null,
                token
        );

        mockMvc.perform(
                get(
                        "/api/products/{productId}/discussion",
                        product.getId()
                )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content")
                .value("Discussion without a review"));

        assertThat(countComments(product.getId()))
                .isEqualTo(1);
    }

    // =========================================================
    // 4. REJECTING A REVIEW DOES NOT DISABLE DISCUSSION
    // =========================================================

    @Test
    void discussionShouldRemainAvailableAfterReviewIsRejected()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        fixture.review().setStatus(ProductReviewStatus.REJECTED);
        productReviewRepository.saveAndFlush(fixture.review());

        User user = createUser("CUSTOMER");
        String token = createToken(user, "CUSTOMER");

        postComment(
                fixture.product().getId(),
                "Discussion remains available",
                null,
                token
        );

        mockMvc.perform(
                get(
                        "/api/products/{productId}/discussion",
                        fixture.product().getId()
                )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].content")
                .value("Discussion remains available"));

        assertThat(countComments(fixture.product().getId()))
                .isEqualTo(1);
    }

    // =========================================================
    // 5. ONLY OWNER CAN EDIT
    // =========================================================

    @Test
    void onlyCommentOwnerShouldBeAbleToEditComment()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        Long commentId = postComment(
                fixture.product().getId(),
                "Original comment",
                null,
                ownerToken
        );

        User anotherUser = createUser("CUSTOMER");
        String anotherToken = createToken(
                anotherUser,
                "CUSTOMER"
        );

        mockMvc.perform(
                patch(
                        "/api/product-discussion-comments/{commentId}",
                        commentId
                )
                .with(bearer(anotherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateCommentJson("Unauthorized edit"))
        )
        .andExpect(status().isForbidden());

        mockMvc.perform(
                patch(
                        "/api/product-discussion-comments/{commentId}",
                        commentId
                )
                .with(bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateCommentJson("Updated comment"))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").value("Updated comment"));
    }

    // =========================================================
    // 6. OWNER CAN DELETE COMMENT
    // =========================================================

    @Test
    void commentOwnerShouldBeAbleToDeleteOwnComment()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        Long commentId = postComment(
                fixture.product().getId(),
                "Comment to delete",
                null,
                ownerToken
        );

        mockMvc.perform(
                delete(
                        "/api/product-discussion-comments/{commentId}",
                        commentId
                )
                .with(bearer(ownerToken))
        )
        .andExpect(status().isNoContent());

        assertThat(countComments(fixture.product().getId()))
                .isZero();
    }

    // =========================================================
    // 7. ADMIN CAN DELETE ANOTHER USER'S COMMENT
    // =========================================================

    @Test
    void adminShouldBeAbleToDeleteAnotherUsersComment()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        User admin = createUser("ADMIN");
        String adminToken = createToken(admin, "ADMIN");

        Long commentId = postComment(
                fixture.product().getId(),
                "Customer comment",
                null,
                ownerToken
        );

        mockMvc.perform(
                delete(
                        "/api/product-discussion-comments/{commentId}",
                        commentId
                )
                .with(bearer(adminToken))
        )
        .andExpect(status().isNoContent());

        assertThat(countComments(fixture.product().getId()))
                .isZero();
    }

    // =========================================================
    // 8. PARENT DELETION CASCADES TO REPLIES AND THEIR LIKES
    // =========================================================

    @Test
    void deletingParentShouldDeleteAllNestedRepliesAndTheirLikes()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        Long parentId = postComment(
                fixture.product().getId(),
                "Parent comment",
                null,
                ownerToken
        );

        Long childId = postComment(
                fixture.product().getId(),
                "Child reply",
                parentId,
                ownerToken
        );

        Long grandchildId = postComment(
                fixture.product().getId(),
                "Grandchild reply",
                childId,
                ownerToken
        );

        User liker = createUser("CUSTOMER");
        String likerToken = createToken(liker, "CUSTOMER");

        mockMvc.perform(
                put(
                        "/api/product-discussion-comments/{commentId}/like",
                        childId
                )
                .with(bearer(likerToken))
        )
        .andExpect(status().isOk());

        mockMvc.perform(
                put(
                        "/api/product-discussion-comments/{commentId}/like",
                        grandchildId
                )
                .with(bearer(likerToken))
        )
        .andExpect(status().isOk());

        assertThat(countCommentLikes(childId, liker.getId()))
                .isEqualTo(1);

        assertThat(countCommentLikes(grandchildId, liker.getId()))
                .isEqualTo(1);

        mockMvc.perform(
                delete(
                        "/api/product-discussion-comments/{commentId}",
                        parentId
                )
                .with(bearer(ownerToken))
        )
        .andExpect(status().isNoContent());

        entityManager.flush();

        Integer remainingComments = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_review_comments
                WHERE id IN (?, ?, ?)
                """,
                Integer.class,
                parentId,
                childId,
                grandchildId
        );

        Integer remainingLikes = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM product_review_comment_likes
                WHERE comment_id IN (?, ?)
                """,
                Integer.class,
                childId,
                grandchildId
        );

        assertThat(remainingComments).isZero();
        assertThat(remainingLikes).isZero();
    }

    // =========================================================
    // 9. REVIEW LIKE / UNLIKE / DUPLICATE LIKE
    // =========================================================

    @Test
    void reviewLikeShouldBeIdempotentAndUnlikeShouldRemoveLike()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        User liker = createUser("CUSTOMER");
        String token = createToken(liker, "CUSTOMER");

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(
                    put(
                            "/api/product-reviews/{reviewId}/like",
                            fixture.review().getId()
                    )
                    .with(bearer(token))
            )
            .andExpect(status().isOk());
        }

        assertThat(
                countReviewLikes(
                        fixture.review().getId(),
                        liker.getId()
                )
        ).isEqualTo(1);

        mockMvc.perform(
                delete(
                        "/api/product-reviews/{reviewId}/like",
                        fixture.review().getId()
                )
                .with(bearer(token))
        )
        .andExpect(status().isOk());

        assertThat(
                countReviewLikes(
                        fixture.review().getId(),
                        liker.getId()
                )
        ).isZero();
    }

    // =========================================================
    // 10. COMMENT LIKE / UNLIKE / DUPLICATE LIKE
    // =========================================================

    @Test
    void commentLikeShouldBeIdempotentAndUnlikeShouldRemoveLike()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        Long commentId = postComment(
                fixture.product().getId(),
                "Comment to like",
                null,
                ownerToken
        );

        User liker = createUser("CUSTOMER");
        String likerToken = createToken(liker, "CUSTOMER");

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(
                    put(
                            "/api/product-discussion-comments/{commentId}/like",
                            commentId
                    )
                    .with(bearer(likerToken))
            )
            .andExpect(status().isOk());
        }

        assertThat(countCommentLikes(commentId, liker.getId()))
                .isEqualTo(1);

        mockMvc.perform(
                delete(
                        "/api/product-discussion-comments/{commentId}/like",
                        commentId
                )
                .with(bearer(likerToken))
        )
        .andExpect(status().isOk());

        assertThat(countCommentLikes(commentId, liker.getId()))
                .isZero();
    }

    // =========================================================
    // 11. ANONYMOUS USER CANNOT INTERACT
    // =========================================================

    @Test
    void anonymousUserShouldNotBeAbleToCommentOrLike()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        mockMvc.perform(
                post(
                        "/api/products/{productId}/discussion",
                        fixture.product().getId()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content(commentJson("Anonymous comment", null))
        )
        .andExpect(status().isUnauthorized());

        mockMvc.perform(
                put(
                        "/api/product-reviews/{reviewId}/like",
                        fixture.review().getId()
                )
        )
        .andExpect(status().isUnauthorized());

        assertThat(countComments(fixture.product().getId()))
                .isZero();

        entityManager.flush();

        assertThat(
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM product_review_likes
                        WHERE review_id = ?
                        """,
                        Integer.class,
                        fixture.review().getId()
                )
        ).isZero();
    }

    // =========================================================
    // 12. ANOTHER USER CANNOT DELETE SOMEONE ELSE'S COMMENT
    // =========================================================

    @Test
    void anotherCustomerShouldNotDeleteComment()
            throws Exception {

        ReviewFixture fixture = createApprovedReviewFixture();

        String ownerToken = createToken(
                fixture.customer(),
                "CUSTOMER"
        );

        User anotherCustomer = createUser("CUSTOMER");
        String anotherToken = createToken(
                anotherCustomer,
                "CUSTOMER"
        );

        Long commentId = postComment(
                fixture.product().getId(),
                "Owner comment",
                null,
                ownerToken
        );

        mockMvc.perform(
                delete(
                        "/api/product-discussion-comments/{commentId}",
                        commentId
                )
                .with(bearer(anotherToken))
        )
        .andExpect(status().isForbidden());

        assertThat(countComments(fixture.product().getId()))
                .isEqualTo(1);
    }
}

package com.electronics.backend.repository;

import com.electronics.backend.entity.AppNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

public interface AppNotificationRepository extends JpaRepository<AppNotification, Long> {
    boolean existsByDedupeKey(String dedupeKey);
    Optional<AppNotification> findByDedupeKey(String dedupeKey);
    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO app_notifications (recipient_user_id, actor_user_id, type, title, message, target_url, dedupe_key, read_at, visible_in_app, created_at) VALUES (:recipientId, :actorId, :type, :title, :message, :targetUrl, :dedupeKey, :readAt, :visibleInApp, CURRENT_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE id=id", nativeQuery = true)
    int insertIdempotent(@Param("recipientId") Long recipientId, @Param("actorId") Long actorId,
            @Param("type") String type, @Param("title") String title, @Param("message") String message,
            @Param("targetUrl") String targetUrl, @Param("dedupeKey") String dedupeKey, @Param("readAt") LocalDateTime readAt,
            @Param("visibleInApp") boolean visibleInApp);
    Page<AppNotification> findAllByRecipient_IdAndVisibleInAppTrueOrderByCreatedAtDescIdDesc(Long recipientId, Pageable pageable);
    Page<AppNotification> findAllByRecipient_IdAndVisibleInAppTrueAndReadAtIsNullOrderByCreatedAtDescIdDesc(Long recipientId, Pageable pageable);
    long countByRecipient_IdAndVisibleInAppTrueAndReadAtIsNull(Long recipientId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AppNotification n set n.readAt=:at where n.id=:id and n.recipient.id=:userId and n.visibleInApp=true and n.readAt is null")
    int markRead(@Param("id") Long id, @Param("userId") Long userId, @Param("at") LocalDateTime at);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AppNotification n set n.readAt=null where n.id=:id and n.recipient.id=:userId and n.visibleInApp=true")
    int markUnread(@Param("id") Long id, @Param("userId") Long userId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AppNotification n set n.readAt=:at where n.recipient.id=:userId and n.visibleInApp=true and n.readAt is null")
    int markAllRead(@Param("userId") Long userId, @Param("at") LocalDateTime at);
    @Modifying
    @Query("delete from AppNotification n where n.id=:id and n.recipient.id=:recipientId and n.visibleInApp=true")
    int deleteVisibleByIdAndRecipient(@Param("id") Long id, @Param("recipientId") Long recipientId);
    void deleteAllByRecipient_Id(Long recipientId);
    boolean existsByIdAndRecipient_IdAndVisibleInAppTrue(Long id, Long recipientId);
}

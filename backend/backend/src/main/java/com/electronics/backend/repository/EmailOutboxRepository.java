package com.electronics.backend.repository;

import com.electronics.backend.entity.EmailOutbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailOutboxRepository
        extends JpaRepository<EmailOutbox, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE email_outbox SET status='FAILED', last_error='Cancelled because account deletion was completed' WHERE recipient_email=:email AND status='PENDING'", nativeQuery = true)
    int cancelPendingForRecipient(@Param("email") String email);

    List<EmailOutbox> findByStatusAndNextAttemptAtLessThanEqual(
            com.electronics.backend.enums.EmailOutboxStatus status,
            LocalDateTime currentTime
    );

    @Query(value = """
            SELECT *
            FROM email_outbox
            WHERE status = 'PENDING'
              AND next_attempt_at <= :currentTime
              AND attempt_count < max_attempts
            ORDER BY created_at ASC, id ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<EmailOutbox> findNextPendingEmail(
            @Param("currentTime") LocalDateTime currentTime
    );



    @Modifying(clearAutomatically = true, flushAutomatically = true)
        @Query(value = """
                UPDATE email_outbox
                SET status = CASE
                        WHEN attempt_count >= max_attempts THEN 'FAILED'
                        ELSE 'PENDING'
                END,
                locked_at = NULL,
                next_attempt_at = :currentTime,
                last_error = 'Recovered stale processing email'
                WHERE status = 'PROCESSING'
                AND locked_at IS NOT NULL
                AND locked_at <= :staleBefore
                """, nativeQuery = true)
        int recoverStaleEmails(
                @Param("staleBefore") LocalDateTime staleBefore,
                @Param("currentTime") LocalDateTime currentTime
        );
}
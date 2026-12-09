
package com.electronics.backend.repository;

import com.electronics.backend.entity.UserSession;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserSessionRepository
        extends JpaRepository<UserSession, Long> {

    /**
     * Used during refresh-token rotation.
     * Pessimistic locking prevents concurrent refresh operations
     * from successfully rotating the same refresh token.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT session
        FROM UserSession session
        WHERE session.refreshTokenHash = :tokenHash
        """)
    Optional<UserSession> findByRefreshTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    /**
     * Used during JWT authentication.
     * This is a read-only lookup, so no pessimistic lock is required.
     */
    @Query("""
        SELECT session
        FROM UserSession session
        WHERE session.id = :sessionId
        AND session.user.id = :userId
        """)
    Optional<UserSession> findByIdAndUserId(
            @Param("sessionId") Long sessionId,
            @Param("userId") Long userId
    );

    @Modifying(flushAutomatically = true)
    @Query("""
        UPDATE UserSession session
        SET session.revokedAt = :revokedAt
        WHERE session.id = :sessionId
        AND session.revokedAt IS NULL
        """)
    int revokeSession(
            @Param("sessionId") Long sessionId,
            @Param("revokedAt") LocalDateTime revokedAt
    );

    @Modifying
    @Query("""
        UPDATE UserSession session
        SET session.revokedAt = :revokedAt
        WHERE session.familyId = :familyId
        AND session.revokedAt IS NULL
        """)
    int revokeActiveSessionsByFamilyId(
            @Param("familyId") String familyId,
            @Param("revokedAt") LocalDateTime revokedAt
    );

    @Modifying
    @Query("""
        UPDATE UserSession session
        SET session.revokedAt = :revokedAt
        WHERE session.user.id = :userId
        AND session.revokedAt IS NULL
        """)
    int revokeAllActiveSessionsByUserId(
            @Param("userId") Long userId,
            @Param("revokedAt") LocalDateTime revokedAt
    );

    @Query("""
        SELECT session
        FROM UserSession session
        WHERE session.user.id = :userId
        AND session.revokedAt IS NULL
        AND session.expiresAt > :now
        AND session.absoluteExpiresAt > :now
        ORDER BY session.lastUsedAt DESC
        """)
    List<UserSession> findActiveSessions(
            @Param("userId") Long userId,
            @Param("now") LocalDateTime now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE UserSession session
        SET session.revokedAt = :now
        WHERE session.user.id = :userId
        AND session.id <> :currentId
        AND session.revokedAt IS NULL
        """)
    int revokeOtherSessions(
            @Param("userId") Long userId,
            @Param("currentId") Long currentId,
            @Param("now") LocalDateTime now
    );
}

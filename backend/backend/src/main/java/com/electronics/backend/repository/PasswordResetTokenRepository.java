package com.electronics.backend.repository;

import com.electronics.backend.entity.PasswordResetToken;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT token
        FROM PasswordResetToken token
        JOIN FETCH token.user
        WHERE token.tokenHash = :tokenHash
        """)
    Optional<PasswordResetToken> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    // Invalidate every previously unused reset token for this user.
    @Modifying
    @Query("""
        UPDATE PasswordResetToken token
        SET token.usedAt = :now
        WHERE token.user.id = :userId
          AND token.usedAt IS NULL
        """)
    int invalidateUnusedTokens(
            @Param("userId") Long userId,
            @Param("now") LocalDateTime now
    );
}
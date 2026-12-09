package com.electronics.backend.repository;

import com.electronics.backend.entity.AuthRateLimit;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AuthRateLimitRepository
        extends JpaRepository<AuthRateLimit, Long> {

    @Modifying
    @Query(
        value = """
            INSERT IGNORE INTO auth_rate_limits (
                identifier_hash,
                attempt_count,
                window_started_at,
                updated_at
            )
            VALUES (
                :hash,
                0,
                :now,
                :now
            )
            """,
        nativeQuery = true
    )
    int insertIfAbsent(
        @Param("hash") String hash,
        @Param("now") LocalDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
        FROM AuthRateLimit r
        WHERE r.identifierHash = :hash
        """)
    Optional<AuthRateLimit> findByHashForUpdate(
        @Param("hash") String hash
    );


    @Modifying
    @Query("""
        DELETE FROM AuthRateLimit r
        WHERE r.identifierHash = :hash
        """)
    int deleteByIdentifierHash(@Param("hash") String hash);
}
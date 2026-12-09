package com.electronics.backend.repository;

import com.electronics.backend.entity.Coupon;
import com.electronics.backend.enums.CouponStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    Optional<Coupon> findByCode(String code);

    boolean existsByCode(String code);

    List<Coupon> findAllByOrderByCreatedAtDesc();

    List<Coupon> findAllByStatusOrderByCreatedAtDesc(
        CouponStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.id = :id
    """)
    Optional<Coupon> findByIdForUpdate(
        @Param("id") Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.code = :code
    """)
    Optional<Coupon> findByCodeForUpdate(
        @Param("code") String code
    );

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.code = :code
          AND c.status = :status
          AND c.startsAt <= :now
          AND c.endsAt > :now
    """)
    Optional<Coupon> findCurrentlyAvailable(
        @Param("code") String code,
        @Param("status") CouponStatus status,
        @Param("now") LocalDateTime now
    );
}
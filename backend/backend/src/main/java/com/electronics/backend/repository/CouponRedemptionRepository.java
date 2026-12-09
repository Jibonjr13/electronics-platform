package com.electronics.backend.repository;

import com.electronics.backend.entity.CouponRedemption;
import com.electronics.backend.enums.CouponRedemptionStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface CouponRedemptionRepository
        extends JpaRepository<CouponRedemption, Long> {

    Optional<CouponRedemption> findByOrder_Id(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
        FROM CouponRedemption r
        WHERE r.order.id = :orderId
    """)
    Optional<CouponRedemption> findByOrderIdForUpdate(
            @Param("orderId") Long orderId
    );

    long countByCoupon_IdAndCustomer_IdAndStatusIn(
            Long couponId,
            Long customerId,
            Collection<CouponRedemptionStatus> statuses
    );

    boolean existsByOrder_Id(Long orderId);
}
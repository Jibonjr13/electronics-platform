package com.electronics.backend.repository;

import com.electronics.backend.entity.CouponProductRule;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CouponProductRuleRepository
        extends JpaRepository<CouponProductRule, Long> {

    List<CouponProductRule> findAllByCoupon_Id(Long couponId);

    List<CouponProductRule> findAllByCoupon_IdAndExcluded(
        Long couponId,
        boolean excluded
    );

    boolean existsByCoupon_IdAndProduct_IdAndExcluded(
        Long couponId,
        Long productId,
        boolean excluded
    );

    void deleteAllByCoupon_Id(Long couponId);
}
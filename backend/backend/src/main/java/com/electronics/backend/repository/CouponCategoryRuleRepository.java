package com.electronics.backend.repository;

import com.electronics.backend.entity.CouponCategoryRule;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CouponCategoryRuleRepository
        extends JpaRepository<CouponCategoryRule, Long> {

    List<CouponCategoryRule> findAllByCoupon_Id(Long couponId);

    List<CouponCategoryRule> findAllByCoupon_IdAndExcluded(
        Long couponId,
        boolean excluded
    );

    boolean existsByCoupon_IdAndCategory_IdAndExcluded(
        Long couponId,
        Long categoryId,
        boolean excluded
    );

    void deleteAllByCoupon_Id(Long couponId);
}
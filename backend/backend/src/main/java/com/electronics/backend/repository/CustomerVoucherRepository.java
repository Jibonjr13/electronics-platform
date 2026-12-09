package com.electronics.backend.repository;

import com.electronics.backend.entity.CustomerVoucher;
import com.electronics.backend.enums.CustomerVoucherStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerVoucherRepository
        extends JpaRepository<CustomerVoucher, Long> {

    Optional<CustomerVoucher> findByCoupon_IdAndCustomer_Id(
            Long couponId,
            Long customerId
    );

    List<CustomerVoucher> findAllByCustomer_IdOrderByCollectedAtDesc(
            Long customerId
    );

    List<CustomerVoucher>
    findAllByCustomer_IdAndStatusOrderByCollectedAtDesc(
            Long customerId,
            CustomerVoucherStatus status
    );

    Optional<CustomerVoucher> findByIdAndCustomer_Id(
            Long voucherId,
            Long customerId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT v
        FROM CustomerVoucher v
        WHERE v.id = :voucherId
          AND v.customer.id = :customerId
    """)
    Optional<CustomerVoucher> findByIdAndCustomerIdForUpdate(
            @Param("voucherId") Long voucherId,
            @Param("customerId") Long customerId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT v
        FROM CustomerVoucher v
        WHERE v.coupon.id = :couponId
          AND v.customer.id = :customerId
    """)
    Optional<CustomerVoucher> findByCouponIdAndCustomerIdForUpdate(
            @Param("couponId") Long couponId,
            @Param("customerId") Long customerId
    );

    boolean existsByCoupon_IdAndCustomer_Id(
            Long couponId,
            Long customerId
    );

    List<CustomerVoucher> findAllByCustomer_EmailOrderByCollectedAtDesc(
                String email
        );

        List<CustomerVoucher>
        findAllByCustomer_EmailAndStatusOrderByCollectedAtDesc(
                String email,
                CustomerVoucherStatus status
        );
}
package com.electronics.backend.service;

import com.electronics.backend.entity.*;
import com.electronics.backend.enums.*;
import com.electronics.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CouponRedemptionLifecycleService {
    private final CouponRedemptionRepository redemptionRepository;
    private final CouponRepository couponRepository;
    private final CustomerVoucherRepository voucherRepository;

    @Transactional
    public void redeem(Order order) {
        Optional<CouponRedemption> found = redemptionRepository.findByOrder_Id(order.getId());
        if (found.isEmpty() || found.get().getStatus() != CouponRedemptionStatus.RESERVED) return;
        CouponRedemption redemption = found.get();
        Coupon coupon = couponRepository.findByIdForUpdate(redemption.getCoupon().getId()).orElseThrow();
        redemption.setStatus(CouponRedemptionStatus.REDEEMED);
        redemption.setRedeemedAt(LocalDateTime.now());
        coupon.setReservedUsageCount(Math.max(0L, coupon.getReservedUsageCount() - 1L));
        coupon.setRedeemedUsageCount(coupon.getRedeemedUsageCount() + 1L);
        couponRepository.save(coupon);
        if (redemption.getWalletVoucher() != null) {
            CustomerVoucher voucher = voucherRepository.findByIdAndCustomerIdForUpdate(
                    redemption.getWalletVoucher().getId(), redemption.getCustomer().getId()).orElseThrow();
            voucher.setStatus(CustomerVoucherStatus.REDEEMED);
            voucher.setRedeemedOrder(order);
            voucherRepository.save(voucher);
        }
        redemptionRepository.save(redemption);
    }

    @Transactional
    public void release(Order order, String reason) {
        Optional<CouponRedemption> found = redemptionRepository.findByOrder_Id(order.getId());
        if (found.isEmpty() || found.get().getStatus() != CouponRedemptionStatus.RESERVED) return;
        CouponRedemption redemption = found.get();
        Coupon coupon = couponRepository.findByIdForUpdate(redemption.getCoupon().getId()).orElseThrow();
        redemption.setStatus(CouponRedemptionStatus.RELEASED);
        redemption.setReleasedAt(LocalDateTime.now());
        redemption.setRestorationReason(reason);
        coupon.setReservedUsageCount(Math.max(0L, coupon.getReservedUsageCount() - 1L));
        couponRepository.save(coupon);
        if (redemption.getWalletVoucher() != null) {
            CustomerVoucher voucher = voucherRepository.findByIdAndCustomerIdForUpdate(
                    redemption.getWalletVoucher().getId(), redemption.getCustomer().getId()).orElseThrow();
            if (LocalDateTime.now().isBefore(coupon.getEndsAt())) {
                voucher.setStatus(CustomerVoucherStatus.AVAILABLE);
                voucher.setReservedOrder(null);
            } else {
                voucher.setStatus(CustomerVoucherStatus.EXPIRED);
            }
            voucherRepository.save(voucher);
        }
        redemptionRepository.save(redemption);
    }

    @Transactional
    public void restoreAfterFullRefund(Order order, String reason) {
        Optional<CouponRedemption> found = redemptionRepository.findByOrder_Id(order.getId());
        if (found.isEmpty() || found.get().getStatus() != CouponRedemptionStatus.REDEEMED) return;
        CouponRedemption redemption = found.get();
        Coupon coupon = couponRepository.findByIdForUpdate(redemption.getCoupon().getId()).orElseThrow();
        if (!coupon.isAllowWalletRestoration()) return;
        redemption.setStatus(CouponRedemptionStatus.RESTORED);
        redemption.setRestoredAt(LocalDateTime.now());
        redemption.setRestorationReason(reason);
        coupon.setRedeemedUsageCount(Math.max(0L, coupon.getRedeemedUsageCount() - 1L));
        couponRepository.save(coupon);
        if (redemption.getWalletVoucher() != null) {
            CustomerVoucher voucher = voucherRepository.findByIdAndCustomerIdForUpdate(
                    redemption.getWalletVoucher().getId(), redemption.getCustomer().getId()).orElseThrow();
            voucher.setRedeemedOrder(null);
            voucher.setReservedOrder(null);
            voucher.setStatus(LocalDateTime.now().isBefore(coupon.getEndsAt())
                    ? CustomerVoucherStatus.AVAILABLE : CustomerVoucherStatus.EXPIRED);
            voucherRepository.save(voucher);
        }
        redemptionRepository.save(redemption);
    }
}

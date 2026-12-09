package com.electronics.backend.service;

import com.electronics.backend.dto.CollectVoucherRequest;
import com.electronics.backend.dto.CustomerVoucherResponse;

import com.electronics.backend.entity.Coupon;
import com.electronics.backend.entity.CustomerVoucher;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.CouponStatus;
import com.electronics.backend.enums.CustomerVoucherStatus;

import com.electronics.backend.repository.CouponRepository;
import com.electronics.backend.repository.CustomerVoucherRepository;
import com.electronics.backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class CustomerCouponWalletService {

    private final CouponRepository couponRepository;
    private final CustomerVoucherRepository customerVoucherRepository;
    private final UserRepository userRepository;

    public CustomerVoucherResponse collectVoucher(
            String email,
            CollectVoucherRequest request
    ) {

        User customer = findActiveCustomer(email);

        String code = normalizeCode(request.getCode());

        // Lock coupon to serialize simultaneous collection attempts.
        Coupon coupon = couponRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Coupon not found"
                ));

        var existingVoucher =
                customerVoucherRepository
                        .findByCouponIdAndCustomerIdForUpdate(
                                coupon.getId(),
                                customer.getId()
                        );

        if (existingVoucher.isPresent()) {
            return toResponse(existingVoucher.get());
        }

        validateCollectibleCoupon(coupon);

        CustomerVoucher voucher = new CustomerVoucher();

        voucher.setCoupon(coupon);
        voucher.setCustomer(customer);
        voucher.setStatus(CustomerVoucherStatus.AVAILABLE);

        return toResponse(
                customerVoucherRepository.save(voucher)
        );
    }

    @Transactional
    public List<CustomerVoucherResponse> getMyVouchers(
            String email,
            CustomerVoucherStatus status
    ) {

        User customer = findActiveCustomer(email);

        List<CustomerVoucher> vouchers = customerVoucherRepository
                .findAllByCustomer_IdOrderByCollectedAtDesc(customer.getId());
        LocalDateTime now = LocalDateTime.now();
        for (CustomerVoucher voucher : vouchers) {
            if (voucher.getStatus() == CustomerVoucherStatus.AVAILABLE
                    && !now.isBefore(voucher.getCoupon().getEndsAt())) {
                voucher.setStatus(CustomerVoucherStatus.EXPIRED);
            }
        }
        return vouchers.stream()
                .filter(v -> status == null || v.getStatus() == status)
                .map(this::toResponse)
                .toList();
    }

    private User findActiveCustomer(String email) {

        User customer = userRepository.findByEmailWithRoles(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Customer account not found"
                ));

        if (customer.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Customer account is not active"
            );
        }

        boolean isCustomer = customer.getRoles()
                .stream()
                .anyMatch(role -> "CUSTOMER".equals(role.getName()));

        if (!isCustomer) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Customer access required"
            );
        }

        return customer;
    }

    private void validateCollectibleCoupon(Coupon coupon) {

        LocalDateTime now = LocalDateTime.now();

        if (!coupon.isCollectible()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This coupon cannot be collected"
            );
        }

        if (coupon.getStatus() != CouponStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This coupon is not active"
            );
        }

        if (now.isBefore(coupon.getStartsAt())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This coupon is not available yet"
            );
        }

        if (!now.isBefore(coupon.getEndsAt())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This coupon has expired"
            );
        }
    }

    private String normalizeCode(String code) {

        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Coupon code is required"
            );
        }

        String normalized = code.trim().toUpperCase(Locale.ROOT);

        if (!normalized.matches("^[A-Z0-9_-]{1,60}$")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid coupon code format"
            );
        }

        return normalized;
    }

    private CustomerVoucherResponse toResponse(
            CustomerVoucher voucher
    ) {

        Coupon coupon = voucher.getCoupon();

        return new CustomerVoucherResponse(
                voucher.getId(),
                coupon.getId(),
                coupon.getCode(),
                coupon.getName(),
                coupon.getDescription(),
                coupon.getDiscountType().name(),
                coupon.getDiscountValue(),
                coupon.getMaxDiscountAmount(),
                coupon.getMinOrderAmount(),
                voucher.getStatus(),
                coupon.getStartsAt(),
                coupon.getEndsAt(),
                voucher.getCollectedAt()
        );
    }
}
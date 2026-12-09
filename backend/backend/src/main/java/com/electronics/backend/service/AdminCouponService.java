package com.electronics.backend.service;

import com.electronics.backend.dto.*;
import com.electronics.backend.entity.*;
import com.electronics.backend.enums.*;
import com.electronics.backend.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminCouponService {

    private final CouponRepository couponRepository;
    private final CouponProductRuleRepository productRuleRepository;
    private final CouponCategoryRuleRepository categoryRuleRepository;
    private final CouponBrandRuleRepository brandRuleRepository;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final UserRepository userRepository;

    // =====================================================
    // CREATE
    // =====================================================

    public CouponResponse createCoupon(
            CouponCreateRequest request,
            String actorEmail
    ) {
        User actor = findActiveAdmin(actorEmail);

        String code = normalizeCode(request.code());

        if (couponRepository.existsByCode(code)) {
            throw conflict("Coupon code already exists");
        }

        validateConfiguration(
                request.discountType(),
                request.discountValue(),
                request.maxDiscountAmount(),
                request.minOrderAmount(),
                request.usageLimit(),
                request.perCustomerLimit(),
                request.startsAt(),
                request.endsAt(),
                request.collectible(),
                request.allowWalletRestoration()
        );

        validateRules(request.rules());

        Coupon coupon = new Coupon();

        coupon.setCode(code);
        coupon.setName(request.name().trim());
        coupon.setDescription(normalizeDescription(request.description()));

        coupon.setDiscountType(request.discountType());
        coupon.setDiscountValue(request.discountValue());
        coupon.setMaxDiscountAmount(request.maxDiscountAmount());
        coupon.setMinOrderAmount(request.minOrderAmount());

        coupon.setUsageLimit(request.usageLimit());
        coupon.setPerCustomerLimit(request.perCustomerLimit());

        coupon.setAllowProductDiscounts(
                request.allowProductDiscounts()
        );

        coupon.setCollectible(request.collectible());
        coupon.setAllowWalletRestoration(
                request.allowWalletRestoration()
        );

        coupon.setStartsAt(request.startsAt());
        coupon.setEndsAt(request.endsAt());

        coupon.setStatus(CouponStatus.ACTIVE);

        coupon.setCreatedBy(actor);
        coupon.setUpdatedBy(actor);

        Coupon saved = couponRepository.save(coupon);

        replaceRules(saved, request.rules());

        return toResponse(saved);
    }

    // =====================================================
    // GET ALL
    // =====================================================

    @Transactional(readOnly = true)
    public List<CouponResponse> getAllCoupons() {

        return couponRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // =====================================================
    // GET DETAILS
    // =====================================================

    @Transactional(readOnly = true)
    public CouponResponse getCoupon(Long couponId) {

        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> notFound("Coupon not found"));

        return toResponse(coupon);
    }

    // =====================================================
    // UPDATE
    // =====================================================

    public CouponResponse updateCoupon(
            Long couponId,
            CouponUpdateRequest request,
            String actorEmail
    ) {
        User actor = findActiveAdmin(actorEmail);

        Coupon coupon = couponRepository.findByIdForUpdate(couponId)
                .orElseThrow(() -> notFound("Coupon not found"));

        validateConfiguration(
                request.discountType(),
                request.discountValue(),
                request.maxDiscountAmount(),
                request.minOrderAmount(),
                request.usageLimit(),
                request.perCustomerLimit(),
                request.startsAt(),
                request.endsAt(),
                request.collectible(),
                request.allowWalletRestoration()
        );

        validateUsageLimitChange(
                coupon,
                request.usageLimit()
        );

        /*
         * Collectible configuration is immutable after creation.
         * Existing wallet entries must never silently change meaning.
         */
        if (coupon.isCollectible() != request.collectible()
                || coupon.isAllowWalletRestoration()
                    != request.allowWalletRestoration()) {

            throw conflict(
                    "Collectible and wallet restoration settings cannot be changed after coupon creation"
            );
        }

        validateRules(request.rules());

        coupon.setName(request.name().trim());
        coupon.setDescription(normalizeDescription(request.description()));

        coupon.setDiscountType(request.discountType());
        coupon.setDiscountValue(request.discountValue());
        coupon.setMaxDiscountAmount(request.maxDiscountAmount());
        coupon.setMinOrderAmount(request.minOrderAmount());

        coupon.setUsageLimit(request.usageLimit());
        coupon.setPerCustomerLimit(request.perCustomerLimit());

        coupon.setAllowProductDiscounts(
                request.allowProductDiscounts()
        );

        coupon.setStartsAt(request.startsAt());
        coupon.setEndsAt(request.endsAt());

        coupon.setUpdatedBy(actor);

        Coupon saved = couponRepository.save(coupon);

        replaceRules(saved, request.rules());

        return toResponse(saved);
    }

    // =====================================================
    // STATUS UPDATE
    // =====================================================

    public CouponResponse updateCouponStatus(
            Long couponId,
            CouponStatusUpdateRequest request,
            String actorEmail
    ) {
        User actor = findActiveAdmin(actorEmail);

        Coupon coupon = couponRepository.findByIdForUpdate(couponId)
                .orElseThrow(() -> notFound("Coupon not found"));

        coupon.setStatus(request.status());
        coupon.setUpdatedBy(actor);

        return toResponse(couponRepository.save(coupon));
    }

    // =====================================================
    // ADMIN VALIDATION
    // =====================================================

    private User findActiveAdmin(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> notFound("Admin user not found"));

        boolean isAdmin = user.getRoles()
                .stream()
                .anyMatch(role -> "ADMIN".equals(role.getName()));

        if (user.getAccountStatus() != AccountStatus.ACTIVE
                || !isAdmin) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Active administrator permission required"
            );
        }

        return user;
    }

    // =====================================================
    // CONFIGURATION VALIDATION
    // =====================================================

    private void validateConfiguration(
            DiscountType type,
            BigDecimal value,
            BigDecimal maxDiscount,
            BigDecimal minimumOrder,
            Long usageLimit,
            Integer customerLimit,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            boolean collectible,
            boolean walletRestoration
    ) {

        if (type == null || value == null) {
            throw badRequest("Discount type and value are required");
        }

        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw badRequest("Discount value must be greater than zero");
        }

        if (type == DiscountType.PERCENTAGE
                && value.compareTo(new BigDecimal("100")) > 0) {
            throw badRequest("Percentage discount cannot exceed 100");
        }

        if (type == DiscountType.FIXED_AMOUNT
                && maxDiscount != null) {
            throw badRequest(
                    "Maximum discount amount is not allowed for fixed discounts"
            );
        }

        if (maxDiscount != null
                && maxDiscount.compareTo(BigDecimal.ZERO) <= 0) {
            throw badRequest(
                    "Maximum discount amount must be greater than zero"
            );
        }

        if (minimumOrder == null
                || minimumOrder.compareTo(BigDecimal.ZERO) < 0) {
            throw badRequest("Minimum order amount cannot be negative");
        }

        if (usageLimit != null && usageLimit <= 0) {
            throw badRequest("Usage limit must be positive");
        }

        if (customerLimit != null && customerLimit <= 0) {
            throw badRequest("Per-customer limit must be positive");
        }

        if (startsAt == null || endsAt == null
                || !startsAt.isBefore(endsAt)) {
            throw badRequest(
                    "Coupon end date must be after start date"
            );
        }

        if (walletRestoration && !collectible) {
            throw badRequest(
                    "Wallet restoration requires a collectible coupon"
            );
        }
    }

    private void validateUsageLimitChange(
            Coupon coupon,
            Long newLimit
    ) {

        if (newLimit == null) {
            return;
        }

        long currentUsage =
                coupon.getReservedUsageCount()
                + coupon.getRedeemedUsageCount();

        if (newLimit < currentUsage) {
            throw conflict(
                    "Usage limit cannot be lower than reserved and redeemed usage"
            );
        }
    }

    // =====================================================
    // ELIGIBILITY RULE VALIDATION
    // =====================================================

    private void validateRules(CouponRuleRequest rules) {

        if (rules == null) {
            throw badRequest("Coupon eligibility rules are required");
        }

        validateProductIds(rules);
        validateCategoryIds(rules);
        validateBrandIds(rules);
    }

    private void validateProductIds(CouponRuleRequest rules) {

        Set<Long> ids = combine(
                rules.includedProductIds(),
                rules.excludedProductIds()
        );

        if (ids.isEmpty()) {
            return;
        }

        List<Product> products = productRepository.findAllById(ids);

        if (products.size() != ids.size()) {
            throw badRequest(
                    "One or more product IDs do not exist"
            );
        }

        if (products.stream().anyMatch(p -> !p.isActive())) {
            throw badRequest(
                    "Inactive products cannot be added to coupon rules"
            );
        }
    }

    private void validateCategoryIds(CouponRuleRequest rules) {

        Set<Long> ids = combine(
                rules.includedCategoryIds(),
                rules.excludedCategoryIds()
        );

        if (ids.isEmpty()) {
            return;
        }

        List<Category> categories = categoryRepository.findAllById(ids);

        if (categories.size() != ids.size()) {
            throw badRequest(
                    "One or more category IDs do not exist"
            );
        }

        if (categories.stream().anyMatch(c -> !c.isActive())) {
            throw badRequest(
                    "Inactive categories cannot be added to coupon rules"
            );
        }
    }

    private void validateBrandIds(CouponRuleRequest rules) {

        Set<Long> ids = combine(
                rules.includedBrandIds(),
                rules.excludedBrandIds()
        );

        if (ids.isEmpty()) {
            return;
        }

        List<Brand> brands = brandRepository.findAllById(ids);

        if (brands.size() != ids.size()) {
            throw badRequest(
                    "One or more brand IDs do not exist"
            );
        }

        if (brands.stream().anyMatch(b -> !b.isActive())) {
            throw badRequest(
                    "Inactive brands cannot be added to coupon rules"
            );
        }
    }

    private Set<Long> combine(
            List<Long> included,
            List<Long> excluded
    ) {
        if (included == null || excluded == null) {
            throw badRequest("Coupon rule lists cannot be null");
        }

        Set<Long> result = new HashSet<>();

        for (Long id : included) {
            if (id == null || id <= 0 || !result.add(id)) {
                throw badRequest("Invalid or duplicate eligibility ID");
            }
        }

        for (Long id : excluded) {
            if (id == null || id <= 0 || !result.add(id)) {
                throw badRequest(
                        "Invalid, duplicate or overlapping eligibility ID"
                );
            }
        }

        return result;
    }

    // =====================================================
    // RULE PERSISTENCE
    // =====================================================

    private void replaceRules(
            Coupon coupon,
            CouponRuleRequest rules
    ) {

        Long couponId = coupon.getId();

        productRuleRepository.deleteAllByCoupon_Id(couponId);
        categoryRuleRepository.deleteAllByCoupon_Id(couponId);
        brandRuleRepository.deleteAllByCoupon_Id(couponId);

        List<CouponProductRule> productRules = new ArrayList<>();

        for (Long id : rules.includedProductIds()) {
            CouponProductRule rule = new CouponProductRule();
            rule.setCoupon(coupon);
            rule.setProduct(productReference(id));
            rule.setExcluded(false);
            productRules.add(rule);
        }

        for (Long id : rules.excludedProductIds()) {
            CouponProductRule rule = new CouponProductRule();
            rule.setCoupon(coupon);
            rule.setProduct(productReference(id));
            rule.setExcluded(true);
            productRules.add(rule);
        }

        productRuleRepository.saveAll(productRules);

        List<CouponCategoryRule> categoryRules = new ArrayList<>();

        for (Long id : rules.includedCategoryIds()) {
            CouponCategoryRule rule = new CouponCategoryRule();
            rule.setCoupon(coupon);
            rule.setCategory(categoryReference(id));
            rule.setExcluded(false);
            categoryRules.add(rule);
        }

        for (Long id : rules.excludedCategoryIds()) {
            CouponCategoryRule rule = new CouponCategoryRule();
            rule.setCoupon(coupon);
            rule.setCategory(categoryReference(id));
            rule.setExcluded(true);
            categoryRules.add(rule);
        }

        categoryRuleRepository.saveAll(categoryRules);

        List<CouponBrandRule> brandRules = new ArrayList<>();

        for (Long id : rules.includedBrandIds()) {
            CouponBrandRule rule = new CouponBrandRule();
            rule.setCoupon(coupon);
            rule.setBrand(brandReference(id));
            rule.setExcluded(false);
            brandRules.add(rule);
        }

        for (Long id : rules.excludedBrandIds()) {
            CouponBrandRule rule = new CouponBrandRule();
            rule.setCoupon(coupon);
            rule.setBrand(brandReference(id));
            rule.setExcluded(true);
            brandRules.add(rule);
        }

        brandRuleRepository.saveAll(brandRules);
    }

    private Product productReference(Long id) {
        return productRepository.getReferenceById(id);
    }

    private Category categoryReference(Long id) {
        return categoryRepository.getReferenceById(id);
    }

    private Brand brandReference(Long id) {
        return brandRepository.getReferenceById(id);
    }

    // =====================================================
    // RESPONSE MAPPING
    // =====================================================

    private CouponResponse toResponse(Coupon coupon) {

        Long id = coupon.getId();

        CouponRuleRequest rules = new CouponRuleRequest(
                productRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, false)
                        .stream()
                        .map(r -> r.getProduct().getId())
                        .toList(),

                productRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, true)
                        .stream()
                        .map(r -> r.getProduct().getId())
                        .toList(),

                categoryRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, false)
                        .stream()
                        .map(r -> r.getCategory().getId())
                        .toList(),

                categoryRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, true)
                        .stream()
                        .map(r -> r.getCategory().getId())
                        .toList(),

                brandRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, false)
                        .stream()
                        .map(r -> r.getBrand().getId())
                        .toList(),

                brandRuleRepository
                        .findAllByCoupon_IdAndExcluded(id, true)
                        .stream()
                        .map(r -> r.getBrand().getId())
                        .toList()
        );

        LocalDateTime now = LocalDateTime.now();

        boolean currentlyActive =
                coupon.getStatus() == CouponStatus.ACTIVE
                && !now.isBefore(coupon.getStartsAt())
                && now.isBefore(coupon.getEndsAt());

        return new CouponResponse(
                coupon.getId(),
                coupon.getCode(),
                coupon.getName(),
                coupon.getDescription(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMaxDiscountAmount(),
                coupon.getMinOrderAmount(),
                coupon.getUsageLimit(),
                coupon.getPerCustomerLimit(),
                coupon.getReservedUsageCount(),
                coupon.getRedeemedUsageCount(),
                coupon.isAllowProductDiscounts(),
                coupon.isCollectible(),
                coupon.isAllowWalletRestoration(),
                coupon.getStartsAt(),
                coupon.getEndsAt(),
                coupon.getStatus(),
                currentlyActive,
                rules,
                coupon.getCreatedAt(),
                coupon.getUpdatedAt()
        );
    }

    // =====================================================
    // NORMALIZATION
    // =====================================================

    private String normalizeCode(String code) {

        if (code == null || code.isBlank()) {
            throw badRequest("Coupon code is required");
        }

        String normalized = code.trim().toUpperCase(Locale.ROOT);

        if (!normalized.matches("^[A-Z0-9_-]{1,60}$")) {
            throw badRequest("Invalid coupon code format");
        }

        return normalized;
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    // =====================================================
    // EXCEPTION HELPERS
    // =====================================================

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                message
        );
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }
}
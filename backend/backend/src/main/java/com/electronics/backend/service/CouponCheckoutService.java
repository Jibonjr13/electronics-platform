package com.electronics.backend.service;

import com.electronics.backend.dto.CheckoutRequest;
import com.electronics.backend.entity.*;
import com.electronics.backend.enums.*;
import com.electronics.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CouponCheckoutService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ProductDiscountRepository productDiscountRepository;
    private final CouponRepository couponRepository;
    private final CouponProductRuleRepository productRuleRepository;
    private final CouponCategoryRuleRepository categoryRuleRepository;
    private final CouponBrandRuleRepository brandRuleRepository;
    private final CustomerVoucherRepository voucherRepository;
    private final CouponRedemptionRepository redemptionRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;

    @Transactional
    public Pricing calculate(
            User customer,
            List<CartItem> cartItems,
            Map<Long, Product> products,
            CheckoutRequest request,
            LocalDateTime now
    ) {
        if (request.couponCode() != null && !request.couponCode().isBlank()
                && request.voucherId() != null) {
            throw bad("Use either a coupon code or a wallet voucher, not both");
        }

        List<Long> productIds = products.keySet().stream()
                .sorted()
                .toList();

        Map<Long, ProductDiscount> discounts = new HashMap<>();

        if (!productIds.isEmpty()) {
            productDiscountRepository.findActiveDiscounts(
                    productIds,
                    DiscountStatus.ENABLED,
                    now
            ).forEach(d -> discounts.put(d.getProduct().getId(), d));
        }

        Map<Long, Line> lines = new LinkedHashMap<>();

        BigDecimal grossSubtotal = ZERO;
        BigDecimal productDiscountTotal = ZERO;

        List<CartItem> orderedCartItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (CartItem cartItem : orderedCartItems) {
            Product product = products.get(cartItem.getProduct().getId());

            BigDecimal unit = product.getPrice()
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal gross = unit.multiply(
                    BigDecimal.valueOf(cartItem.getQuantity())
            ).setScale(2, RoundingMode.HALF_UP);

            ProductDiscount discount = discounts.get(product.getId());

            BigDecimal perUnitDiscount = ZERO;

            if (discount != null) {
                perUnitDiscount = discount.getDiscountType() == DiscountType.PERCENTAGE
                        ? unit.multiply(discount.getDiscountValue())
                                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
                        : discount.getDiscountValue()
                                .setScale(2, RoundingMode.HALF_UP);

                perUnitDiscount = perUnitDiscount.max(ZERO).min(unit);
            }

            FlashSaleItem flashSale = flashSaleItemRepository
                    .findActiveForProductForUpdate(product.getId(), now)
                    .orElse(null);

            if (flashSale != null) {
                BigDecimal flashDiscount = unit.subtract(
                        flashSale.getSalePrice()
                ).max(ZERO);

                int remaining = flashSale.getQuantityLimit()
                        - flashSale.getSoldQuantity()
                        - flashSale.getReservedQuantity();

                if (remaining <= 0 || flashDiscount.compareTo(perUnitDiscount) < 0) {
                    flashSale = null;
                } else {
                    if (remaining < cartItem.getQuantity()) {
                        throw conflict(
                                "Only " + remaining + " flash-sale units remain for "
                                        + product.getName()
                                        + ". Reduce the cart quantity to continue."
                        );
                    }

                    perUnitDiscount = flashDiscount;
                }
            }

            BigDecimal productDiscount = perUnitDiscount
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP)
                    .min(gross);

            BigDecimal afterProduct = gross.subtract(productDiscount)
                    .setScale(2, RoundingMode.HALF_UP);

            lines.put(
                    cartItem.getId(),
                    new Line(
                            cartItem,
                            product,
                            gross,
                            productDiscount,
                            afterProduct,
                            ZERO,
                            flashSale
                    )
            );

            grossSubtotal = grossSubtotal.add(gross);
            productDiscountTotal = productDiscountTotal.add(productDiscount);
        }

        Coupon coupon = null;
        CustomerVoucher voucher = null;

        if (request.voucherId() != null) {
            CustomerVoucher readVoucher = voucherRepository
                    .findByIdAndCustomer_Id(
                            request.voucherId(),
                            customer.getId()
                    )
                    .orElseThrow(() -> notFound("Wallet voucher not found"));

            coupon = couponRepository.findByIdForUpdate(
                    readVoucher.getCoupon().getId()
            ).orElseThrow(() -> notFound("Coupon not found"));

            voucher = voucherRepository.findByIdAndCustomerIdForUpdate(
                    request.voucherId(),
                    customer.getId()
            ).orElseThrow(() -> notFound("Wallet voucher not found"));

            if (!coupon.isCollectible()) {
                throw bad("This coupon is not a wallet coupon");
            }

            if (voucher.getStatus() != CustomerVoucherStatus.AVAILABLE) {
                throw conflict("Wallet voucher is not available");
            }

        } else if (request.couponCode() != null && !request.couponCode().isBlank()) {
            String code = request.couponCode()
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (!code.matches("^[A-Z0-9_-]{1,60}$")) {
                throw bad("Invalid coupon code");
            }

            coupon = couponRepository.findByCodeForUpdate(code)
                    .orElseThrow(() -> notFound("Coupon not found"));

            if (coupon.isCollectible()) {
                throw bad("Collect this coupon to your wallet before using it");
            }
        }

        BigDecimal couponDiscountTotal = ZERO;

        if (coupon != null) {
            validateCoupon(coupon, customer, now);

            List<CouponProductRule> productRules =
                    productRuleRepository.findAllByCoupon_Id(coupon.getId());

            List<CouponCategoryRule> categoryRules =
                    categoryRuleRepository.findAllByCoupon_Id(coupon.getId());

            List<CouponBrandRule> brandRules =
                    brandRuleRepository.findAllByCoupon_Id(coupon.getId());

            boolean hasIncludes = productRules.stream().anyMatch(r -> !r.isExcluded())
                    || categoryRules.stream().anyMatch(r -> !r.isExcluded())
                    || brandRules.stream().anyMatch(r -> !r.isExcluded());

            List<Line> eligible = new ArrayList<>();

            for (Line line : lines.values()) {
                if (!coupon.isAllowProductDiscounts()
                        && line.productDiscount().signum() > 0) {
                    continue;
                }

                if (isExcluded(
                        line.product(),
                        productRules,
                        categoryRules,
                        brandRules
                )) {
                    continue;
                }

                boolean included = !hasIncludes
                        || productRules.stream().anyMatch(
                                r -> !r.isExcluded()
                                        && r.getProduct().getId()
                                                .equals(line.product().getId())
                        )
                        || categoryRules.stream().anyMatch(
                                r -> !r.isExcluded()
                                        && isCategoryWithin(
                                                line.product().getCategory(),
                                                r.getCategory().getId()
                                        )
                        )
                        || brandRules.stream().anyMatch(
                                r -> !r.isExcluded()
                                        && r.getBrand().getId()
                                                .equals(line.product().getBrand().getId())
                        );

                if (included) {
                    eligible.add(line);
                }
            }

            BigDecimal eligibleSubtotal = eligible.stream()
                    .map(Line::afterProduct)
                    .reduce(ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            if (eligible.isEmpty()
                    || eligibleSubtotal.compareTo(coupon.getMinOrderAmount()) < 0) {
                throw bad(
                        "Cart does not meet this coupon's eligible minimum order amount"
                );
            }

            if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
                couponDiscountTotal = eligibleSubtotal
                        .multiply(coupon.getDiscountValue())
                        .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            } else {
                couponDiscountTotal = coupon.getDiscountValue()
                        .setScale(2, RoundingMode.HALF_UP);
            }

            if (coupon.getMaxDiscountAmount() != null) {
                couponDiscountTotal = couponDiscountTotal.min(
                        coupon.getMaxDiscountAmount()
                );
            }

            couponDiscountTotal = couponDiscountTotal
                    .min(eligibleSubtotal)
                    .max(ZERO)
                    .setScale(2, RoundingMode.HALF_UP);

            allocate(couponDiscountTotal, eligible, lines);
        }

        return new Pricing(
                lines,
                grossSubtotal.setScale(2, RoundingMode.HALF_UP),
                productDiscountTotal.setScale(2, RoundingMode.HALF_UP),
                couponDiscountTotal,
                coupon,
                voucher
        );
    }

    @Transactional
    public void reserve(Pricing pricing, User customer, Order order) {
        for (Line line : pricing.lines().values()) {
            if (line.flashSaleItem() != null) {
                FlashSaleItem sale = line.flashSaleItem();

                sale.setReservedQuantity(
                        sale.getReservedQuantity() + line.cartItem().getQuantity()
                );

                flashSaleItemRepository.save(sale);
            }
        }

        if (pricing.coupon() == null) {
            return;
        }

        Coupon coupon = pricing.coupon();

        coupon.setReservedUsageCount(
                coupon.getReservedUsageCount() + 1L
        );

        couponRepository.save(coupon);

        CustomerVoucher voucher = pricing.voucher();

        if (voucher != null) {
            voucher.setStatus(CustomerVoucherStatus.RESERVED);
            voucher.setReservedOrder(order);

            voucherRepository.save(voucher);
        }

        CouponRedemption redemption = new CouponRedemption();

        redemption.setCoupon(coupon);
        redemption.setCustomer(customer);
        redemption.setOrder(order);
        redemption.setWalletVoucher(voucher);
        redemption.setCouponCodeSnapshot(coupon.getCode());
        redemption.setDiscountAmount(pricing.couponDiscount());
        redemption.setStatus(CouponRedemptionStatus.RESERVED);

        redemptionRepository.save(redemption);
    }

    private void validateCoupon(
            Coupon coupon,
            User customer,
            LocalDateTime now
    ) {
        if (coupon.getStatus() != CouponStatus.ACTIVE
                || now.isBefore(coupon.getStartsAt())
                || !now.isBefore(coupon.getEndsAt())) {
            throw bad("Coupon is not currently active");
        }

        long reserved = coupon.getReservedUsageCount() == null
                ? 0
                : coupon.getReservedUsageCount();

        long redeemed = coupon.getRedeemedUsageCount() == null
                ? 0
                : coupon.getRedeemedUsageCount();

        if (coupon.getUsageLimit() != null
                && reserved + redeemed >= coupon.getUsageLimit()) {
            throw conflict("Coupon usage limit has been reached");
        }

        if (coupon.getPerCustomerLimit() != null) {
            long used = redemptionRepository
                    .countByCoupon_IdAndCustomer_IdAndStatusIn(
                            coupon.getId(),
                            customer.getId(),
                            List.of(
                                    CouponRedemptionStatus.RESERVED,
                                    CouponRedemptionStatus.REDEEMED
                            )
                    );

            if (used >= coupon.getPerCustomerLimit()) {
                throw conflict("You have reached this coupon's usage limit");
            }
        }
    }

    private boolean isExcluded(
            Product product,
            List<CouponProductRule> pr,
            List<CouponCategoryRule> cr,
            List<CouponBrandRule> br
    ) {
        return pr.stream().anyMatch(
                r -> r.isExcluded()
                        && r.getProduct().getId().equals(product.getId())
        ) || cr.stream().anyMatch(
                r -> r.isExcluded()
                        && isCategoryWithin(
                                product.getCategory(),
                                r.getCategory().getId()
                        )
        ) || br.stream().anyMatch(
                r -> r.isExcluded()
                        && r.getBrand().getId().equals(product.getBrand().getId())
        );
    }

    private boolean isCategoryWithin(
            Category productCategory,
            Long ruleCategoryId
    ) {
        Category current = productCategory;

        while (current != null) {
            if (Objects.equals(current.getId(), ruleCategoryId)) {
                return true;
            }

            current = current.getParent();
        }

        return false;
    }

    private void allocate(
            BigDecimal total,
            List<Line> eligible,
            Map<Long, Line> lines
    ) {
        if (total.signum() <= 0) {
            return;
        }

        BigDecimal base = eligible.stream()
                .map(Line::afterProduct)
                .reduce(ZERO, BigDecimal::add);

        record Share(Long id, BigDecimal floor, BigDecimal fraction) {}

        List<Share> shares = new ArrayList<>();

        int allocated = 0;
        int target = total.movePointRight(2).intValueExact();

        for (Line line : eligible) {
            BigDecimal raw = total
                    .multiply(line.afterProduct())
                    .divide(base, 12, RoundingMode.DOWN)
                    .movePointRight(2);

            BigDecimal floor = raw.setScale(0, RoundingMode.DOWN);
            int cents = floor.intValueExact();

            allocated += cents;

            shares.add(
                    new Share(
                            line.cartItem().getId(),
                            floor.movePointLeft(2),
                            raw.subtract(floor)
                    )
            );
        }

        int remainder = target - allocated;

        shares.sort(
                Comparator.comparing(Share::fraction)
                        .reversed()
                        .thenComparing(Share::id)
        );

        Map<Long, BigDecimal> allocations = new HashMap<>();

        for (Share share : shares) {
            allocations.put(share.id(), share.floor());
        }

        for (int i = 0; i < remainder; i++) {
            Share share = shares.get(i % shares.size());

            allocations.put(
                    share.id(),
                    allocations.get(share.id()).add(new BigDecimal("0.01"))
            );
        }

        for (Line line : eligible) {
            BigDecimal amount = allocations.getOrDefault(
                    line.cartItem().getId(),
                    ZERO
            );

            lines.put(
                    line.cartItem().getId(),
                    line.withCoupon(amount)
            );
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                message
        );
    }

    public record Line(
            CartItem cartItem,
            Product product,
            BigDecimal gross,
            BigDecimal productDiscount,
            BigDecimal afterProduct,
            BigDecimal couponDiscount,
            FlashSaleItem flashSaleItem
    ) {

        Line withCoupon(BigDecimal value) {
            return new Line(
                    cartItem,
                    product,
                    gross,
                    productDiscount,
                    afterProduct,
                    value,
                    flashSaleItem
            );
        }

        public BigDecimal net() {
            return afterProduct.subtract(couponDiscount)
                    .setScale(2, RoundingMode.HALF_UP);
        }
    }

    public record Pricing(
            Map<Long, Line> lines,
            BigDecimal subtotal,
            BigDecimal productDiscount,
            BigDecimal couponDiscount,
            Coupon coupon,
            CustomerVoucher voucher
    ) {

        public BigDecimal totalDiscount() {
            return productDiscount.add(couponDiscount)
                    .setScale(2, RoundingMode.HALF_UP);
        }
    }
}
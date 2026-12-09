package com.electronics.backend.service;

import com.electronics.backend.dto.*;
import com.electronics.backend.entity.*;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class EmiOfferService {

    private final EmiOfferRepository offerRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    // =========================================
    // Admin Operations
    // =========================================

    public EmiOfferResponse create(EmiOfferRequest request, String email) {

        User admin = admin(email);

        validate(request);

        EmiOffer offer = new EmiOffer();

        apply(offer, request);

        offer.setCreatedBy(admin);
        offer.setUpdatedBy(admin);

        return response(offerRepository.save(offer));
    }

    public EmiOfferResponse update(
            Long id,
            EmiOfferRequest request,
            String email
    ) {

        User admin = admin(email);

        validate(request);

        EmiOffer offer = offerRepository.findByIdForUpdate(id)
                .orElseThrow(this::notFound);

        apply(offer, request);

        offer.setUpdatedBy(admin);

        return response(offer);
    }

    public EmiOfferResponse updateStatus(
            Long id,
            EmiOfferStatusRequest request,
            String email
    ) {

        User admin = admin(email);

        EmiOffer offer = offerRepository.findByIdForUpdate(id)
                .orElseThrow(this::notFound);

        offer.setStatus(request.status());
        offer.setUpdatedBy(admin);

        return response(offer);
    }

    @Transactional(readOnly = true)
    public List<EmiOfferResponse> list() {

        return offerRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::response)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmiOfferResponse get(Long id) {

        EmiOffer offer = offerRepository.findById(id)
                .orElseThrow(this::notFound);

        return response(offer);
    }

    // =========================================
    // Existing Order EMI Eligibility
    // =========================================

    @Transactional(readOnly = true)
    public List<EmiOfferResponse> eligible(
            Long orderId,
            String email
    ) {

        User customer = userRepository.findByEmail(email)
                .orElseThrow(this::notFound);

        Order order = orderRepository.findByIdAndUserId(
                orderId,
                customer.getId()
        ).orElseThrow(this::notFound);

        LocalDateTime now = LocalDateTime.now();

        if (order.getStatus() != OrderStatus.PENDING
                || (order.getExpiresAt() != null
                && !order.getExpiresAt().isAfter(now))) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is not eligible for EMI"
            );
        }

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(this::notFound);

        if (payment.getPaymentMethod()
                != com.electronics.backend.enums.PaymentMethod.ONLINE

                || payment.getCurrency() == null
                || !"BDT".equalsIgnoreCase(payment.getCurrency())

                || (payment.getStatus()
                != com.electronics.backend.enums.PaymentStatus.PENDING

                && payment.getStatus()
                != com.electronics.backend.enums.PaymentStatus.FAILED)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order payment is not eligible for EMI"
            );
        }

        List<OrderItem> items =
                orderItemRepository.findAllByOrderId(orderId);

        return offerRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(offer -> isActiveAt(offer, now))
                .filter(offer ->
                        order.getTotalAmount()
                                .compareTo(offer.getMinimumAmount()) >= 0
                )
                .filter(offer -> eligibleForAllItems(offer, items))
                .map(offer -> response(offer, order.getTotalAmount()))
                .toList();
    }

    // =========================================
    // Orderless Checkout EMI Preview
    // =========================================

    /**
     * Orderless checkout preview.
     *
     * This method only reads the current cart products
     * and calculates eligible EMI offers.
     *
     * It does not:
     * - Create an order
     * - Create a payment
     * - Reserve stock
     * - Reserve coupons or vouchers
     * - Clear the cart
     */
    @Transactional(readOnly = true)
    public List<EmiOfferResponse> eligibleForCheckout(
            BigDecimal payableAmount,
            List<Product> products
    ) {

        if (payableAmount == null
                || products == null
                || products.isEmpty()) {

            return List.of();
        }

        LocalDateTime now = LocalDateTime.now();

        return offerRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(offer -> isActiveAt(offer, now))
                .filter(offer ->
                        payableAmount.compareTo(
                                offer.getMinimumAmount()
                        ) >= 0
                )
                .filter(offer ->
                        eligibleForAllProducts(offer, products)
                )
                .map(offer -> response(offer, payableAmount))
                .toList();
    }

    // =========================================
    // Checkout EMI Selection Validation
    // =========================================

    /**
     * Locks and revalidates the selected EMI offer
     * after checkout pricing locks.
     */
    public void validateCheckoutSelection(
            Long offerId,
            Integer months,
            BigDecimal payableAmount,
            List<Product> products,
            LocalDateTime now
    ) {

        if (offerId == null && months == null) {
            return;
        }

        if (offerId == null || months == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Select both an EMI offer and installment tenure"
            );
        }

        EmiOffer offer = offerRepository.findByIdForUpdate(offerId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Selected EMI offer is no longer available"
                        )
                );

        if (!isActiveAt(offer, now)
                || payableAmount == null
                || payableAmount.compareTo(
                        offer.getMinimumAmount()
                ) < 0
                || !eligibleForAllProducts(offer, products)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Selected bank EMI offer is no longer eligible for this checkout"
            );
        }

        boolean installmentAvailable =
                offer.getInstallments()
                        .stream()
                        .anyMatch(installment ->
                                installment.getMonths().equals(months)
                        );

        if (!installmentAvailable) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selected installment is not available for this bank offer"
            );
        }
    }

    // =========================================
    // Eligibility Helpers
    // =========================================

    private boolean isActiveAt(
            EmiOffer offer,
            LocalDateTime now
    ) {

        return "ACTIVE".equals(offer.getStatus())
                && offer.getStartsAt() != null
                && !now.isBefore(offer.getStartsAt())
                && offer.getEndsAt() != null
                && now.isBefore(offer.getEndsAt());
    }

    private boolean eligibleForAllItems(
            EmiOffer offer,
            List<OrderItem> items
    ) {

        if (items == null || items.isEmpty()) {
            return false;
        }

        List<Product> products = new ArrayList<>();

        for (OrderItem item : items) {

            if (item == null || item.getProduct() == null) {
                return false;
            }

            products.add(item.getProduct());
        }

        return eligibleForAllProducts(offer, products);
    }

    private boolean eligibleForAllProducts(
            EmiOffer offer,
            List<Product> items
    ) {

        if (items == null || items.isEmpty()) {
            return false;
        }

        Set<Long> eligibleProducts =
                parseLongs(offer.getEligibleProductIds());

        Set<Long> excludedProducts =
                parseLongs(offer.getExcludedProductIds());

        Set<Long> eligibleCategories =
                parseLongs(offer.getEligibleCategoryIds());

        Set<Long> excludedCategories =
                parseLongs(offer.getExcludedCategoryIds());

        boolean hasInclude =
                !eligibleProducts.isEmpty()
                || !eligibleCategories.isEmpty();

        for (Product product : items) {

            if (product == null || product.getId() == null) {
                return false;
            }

            Category category = product.getCategory();

            boolean excludedCategory = false;
            boolean includedCategory = false;

            for (
                    Category current = category;
                    current != null;
                    current = current.getParent()
            ) {

                if (excludedCategories.contains(current.getId())) {
                    excludedCategory = true;
                }

                if (eligibleCategories.contains(current.getId())) {
                    includedCategory = true;
                }
            }

            if (excludedProducts.contains(product.getId())
                    || excludedCategory) {

                return false;
            }

            if (hasInclude
                    && !(eligibleProducts.contains(product.getId())
                    || includedCategory)) {

                return false;
            }
        }

        return true;
    }

    // =========================================
    // Admin Validation
    // =========================================

    private User admin(String email) {

        User user = userRepository.findByEmailWithRoles(email)
                .orElseThrow(this::notFound);

        boolean activeAdmin =
                user.getAccountStatus().name().equals("ACTIVE")
                && user.getRoles()
                .stream()
                .anyMatch(role ->
                        "ADMIN".equals(role.getName())
                );

        if (activeAdmin) {
            return user;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Admin access required"
        );
    }

    private void validate(EmiOfferRequest request) {

        if (!request.startsAt().isBefore(request.endsAt())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Offer start must be before end"
            );
        }

        if (new HashSet<>(request.installmentOptions()).size()
                != request.installmentOptions().size()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Duplicate installment option"
            );
        }

        if (request.installmentOptions()
                .stream()
                .anyMatch(months -> months > 36)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Installment duration cannot exceed 36 months"
            );
        }

        if (request.issuerAliases()
                .stream()
                .anyMatch(alias -> normalize(alias).isBlank())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Issuer aliases must contain letters or digits"
            );
        }

        if (new HashSet<>(
                request.issuerAliases()
                        .stream()
                        .map(EmiOfferService::normalize)
                        .toList()
        ).size() != request.issuerAliases().size()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Duplicate issuer aliases"
            );
        }

        if (request.eligibleProductIds() != null
                && request.eligibleProductIds()
                .stream()
                .anyMatch(id -> !productRepository.existsById(id))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown eligible product ID"
            );
        }

        if (request.excludedProductIds() != null
                && request.excludedProductIds()
                .stream()
                .anyMatch(id -> !productRepository.existsById(id))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown excluded product ID"
            );
        }

        if (request.eligibleCategoryIds() != null
                && request.eligibleCategoryIds()
                .stream()
                .anyMatch(id -> !categoryRepository.existsById(id))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown eligible category ID"
            );
        }

        if (request.excludedCategoryIds() != null
                && request.excludedCategoryIds()
                .stream()
                .anyMatch(id -> !categoryRepository.existsById(id))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown excluded category ID"
            );
        }

        Set<Long> productOverlap = new HashSet<>(
                request.eligibleProductIds() == null
                        ? List.of()
                        : request.eligibleProductIds()
        );

        productOverlap.retainAll(
                request.excludedProductIds() == null
                        ? List.of()
                        : request.excludedProductIds()
        );

        Set<Long> categoryOverlap = new HashSet<>(
                request.eligibleCategoryIds() == null
                        ? List.of()
                        : request.eligibleCategoryIds()
        );

        categoryOverlap.retainAll(
                request.excludedCategoryIds() == null
                        ? List.of()
                        : request.excludedCategoryIds()
        );

        if (!productOverlap.isEmpty()
                || !categoryOverlap.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An item cannot be both eligible and excluded"
            );
        }
    }

    // =========================================
    // Entity Mapping
    // =========================================

    private void apply(
            EmiOffer offer,
            EmiOfferRequest request
    ) {

        offer.setIssuerCode(
                request.issuerCode().trim().toUpperCase(Locale.ROOT)
        );

        offer.setIssuerName(request.issuerName().trim());
        offer.setOfferName(request.offerName().trim());

        offer.setMinimumAmount(request.minimumAmount());
        offer.setInterestRate(request.interestRate());

        offer.setStartsAt(request.startsAt());
        offer.setEndsAt(request.endsAt());

        offer.getInstallments().clear();

        for (Integer months : request.installmentOptions()) {

            EmiOfferInstallment installment =
                    new EmiOfferInstallment();

            installment.setOffer(offer);
            installment.setMonths(months);

            offer.getInstallments().add(installment);
        }

        offer.getIssuerAliases().clear();

        for (String alias : request.issuerAliases()) {

            EmiOfferIssuerAlias issuerAlias =
                    new EmiOfferIssuerAlias();

            issuerAlias.setOffer(offer);
            issuerAlias.setAliasValue(alias.trim());
            issuerAlias.setNormalizedAlias(normalize(alias));

            offer.getIssuerAliases().add(issuerAlias);
        }

        offer.setEligibleProductIds(
                join(request.eligibleProductIds())
        );

        offer.setExcludedProductIds(
                join(request.excludedProductIds())
        );

        offer.setEligibleCategoryIds(
                join(request.eligibleCategoryIds())
        );

        offer.setExcludedCategoryIds(
                join(request.excludedCategoryIds())
        );
    }

    // =========================================
    // Response Mapping
    // =========================================

    private EmiOfferResponse response(EmiOffer offer) {
        return response(offer, null);
    }

    private EmiOfferResponse response(
            EmiOffer offer,
            BigDecimal orderAmount
    ) {

        List<Integer> months =
                offer.getInstallments()
                        .stream()
                        .map(EmiOfferInstallment::getMonths)
                        .sorted()
                        .toList();

        List<String> aliases =
                offer.getIssuerAliases()
                        .stream()
                        .map(EmiOfferIssuerAlias::getAliasValue)
                        .sorted()
                        .toList();

        List<EmiInstallmentQuote> quotes =
                orderAmount == null
                        ? List.of()
                        : months.stream()
                        .map(monthsCount -> {

                            BigDecimal total = orderAmount.multiply(
                                    BigDecimal.ONE.add(
                                            offer.getInterestRate().divide(
                                                    new BigDecimal("100"),
                                                    6,
                                                    RoundingMode.HALF_UP
                                            )
                                    )
                            ).setScale(2, RoundingMode.HALF_UP);

                            BigDecimal monthly = total.divide(
                                    BigDecimal.valueOf(monthsCount),
                                    2,
                                    RoundingMode.HALF_UP
                            );

                            return new EmiInstallmentQuote(
                                    monthsCount,
                                    monthly,
                                    total
                            );
                        })
                        .toList();

        return new EmiOfferResponse(
                offer.getId(),
                offer.getIssuerCode(),
                offer.getIssuerName(),
                offer.getOfferName(),
                offer.getMinimumAmount(),
                offer.getInterestRate(),
                offer.getStartsAt(),
                offer.getEndsAt(),
                offer.getStatus(),
                months,
                aliases,
                new ArrayList<>(
                        parseLongs(offer.getEligibleProductIds())
                ),
                new ArrayList<>(
                        parseLongs(offer.getExcludedProductIds())
                ),
                new ArrayList<>(
                        parseLongs(offer.getEligibleCategoryIds())
                ),
                new ArrayList<>(
                        parseLongs(offer.getExcludedCategoryIds())
                ),
                quotes
        );
    }

    // =========================================
    // Utility Methods
    // =========================================

    private static String join(List<? extends Number> values) {

        if (values == null || values.isEmpty()) {
            return null;
        }

        return values.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }

    private static Set<Long> parseLongs(String value) {

        if (value == null || value.isBlank()) {
            return Set.of();
        }

        return Arrays.stream(value.split(","))
                .map(Long::valueOf)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public static String normalize(String value) {

        return value == null
                ? ""
                : value.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
    }

    private ResponseStatusException notFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "EMI offer not found"
        );
    }
}
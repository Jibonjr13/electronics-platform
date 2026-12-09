package com.electronics.backend.service;

import com.electronics.backend.dto.ProductDiscountRequest;
import com.electronics.backend.dto.ProductDiscountResponse;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductDiscount;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.DiscountStatus;
import com.electronics.backend.enums.DiscountType;
import com.electronics.backend.enums.ProductPriceStatus;
import com.electronics.backend.repository.ProductDiscountRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class ProductDiscountService {

    private final ProductDiscountRepository discountRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final AppNotificationService appNotificationService;

    public ProductDiscountService(
            ProductDiscountRepository discountRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            AppNotificationService appNotificationService
    ) {
        this.discountRepository = discountRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.appNotificationService = appNotificationService;
    }

    // =========================================================
    // CREATE DISCOUNT
    // Lock order: Product -> Discount checks
    // =========================================================

    public ProductDiscountResponse createDiscount(
            ProductDiscountRequest request,
            String adminEmail
    ) {
        validateRequest(request);

        User admin = findActiveAdmin(adminEmail);

        Product product = lockProduct(request.productId());

        validateProduct(
                product,
                request.discountType(),
                request.discountValue()
        );

        if (discountRepository.existsByProduct_IdAndStatus(
                product.getId(),
                DiscountStatus.ENABLED
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This product already has an enabled discount. Disable or update it first."
            );
        }

        ProductDiscount discount = new ProductDiscount();

        discount.setProduct(product);
        applyRequest(discount, request);

        discount.setStatus(DiscountStatus.ENABLED);
        discount.setCreatedBy(admin);
        discount.setUpdatedBy(admin);

        ProductDiscount saved = discountRepository.save(discount);
        notifyPromotion(saved, admin);
        return toResponse(saved);
    }

    // =========================================================
    // UPDATE DISCOUNT
    // Lock order: Product -> Discount
    // =========================================================

    public ProductDiscountResponse updateDiscount(
            Long discountId,
            ProductDiscountRequest request,
            String adminEmail
    ) {
        validateRequest(request);

        User admin = findActiveAdmin(adminEmail);

        /*
         * First read without a lock to discover the immutable
         * product association. Then lock Product before Discount.
         */
        ProductDiscount reference = discountRepository.findById(discountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product discount not found"
                ));

        Long existingProductId = reference.getProduct().getId();

        if (!existingProductId.equals(request.productId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A discount cannot be moved to another product. Create a new discount instead."
            );
        }

        Product product = lockProduct(existingProductId);

        ProductDiscount existing = discountRepository.findByIdForUpdate(discountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product discount not found"
                ));

        /*
         * Defensive consistency check. Product association is
         * not editable through this service.
         */
        if (!existing.getProduct().getId().equals(product.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product discount association changed. Please retry."
            );
        }

        validateProduct(
                product,
                request.discountType(),
                request.discountValue()
        );

        applyRequest(existing, request);
        existing.setUpdatedBy(admin);

        ProductDiscount saved = discountRepository.save(existing);
        notifyPromotion(saved, admin);
        return toResponse(saved);
    }

    // =========================================================
    // DISABLE DISCOUNT
    // Lock order: Product -> Discount
    // =========================================================

    public ProductDiscountResponse disableDiscount(
            Long discountId,
            String adminEmail
    ) {
        User admin = findActiveAdmin(adminEmail);

        /*
         * Read the product ID first without acquiring a lock.
         * Then always acquire Product lock before Discount lock.
         */
        ProductDiscount reference = discountRepository.findById(discountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product discount not found"
                ));

        Long productId = reference.getProduct().getId();

        lockProduct(productId);

        ProductDiscount discount = discountRepository.findByIdForUpdate(discountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product discount not found"
                ));

        if (!discount.getProduct().getId().equals(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product discount association changed. Please retry."
            );
        }

        if (discount.getStatus() == DiscountStatus.DISABLED) {
            return toResponse(discount);
        }

        discount.setStatus(DiscountStatus.DISABLED);
        discount.setUpdatedBy(admin);

        return toResponse(discountRepository.save(discount));
    }

    // =========================================================
    // GET DISCOUNT
    // =========================================================

    @Transactional(readOnly = true)
    public ProductDiscountResponse getDiscountById(Long discountId) {

        ProductDiscount discount = discountRepository.findById(discountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product discount not found"
                ));

        return toResponse(discount);
    }

    @Transactional(readOnly = true)
    public List<ProductDiscountResponse> getAllDiscounts() {

        return discountRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductDiscountResponse> getProductDiscountHistory(
            Long productId
    ) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        return discountRepository
                .findAllByProduct_IdOrderByCreatedAtDesc(productId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // =========================================================
    // ADMIN VALIDATION
    // =========================================================

    private User findActiveAdmin(String email) {

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated admin is required"
            );
        }

        User user = userRepository.findByEmailWithRoles(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated admin not found"
                ));

        boolean isAdmin = user.getRoles()
                .stream()
                .map(Role::getName)
                .anyMatch("ADMIN"::equals);

        if (user.getAccountStatus() != AccountStatus.ACTIVE || !isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "An active admin account is required"
            );
        }

        return user;
    }

    // =========================================================
    // PRODUCT LOCK
    // =========================================================

    private Product lockProduct(Long productId) {

        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));
    }

    // =========================================================
    // VALIDATION
    // =========================================================

    private void validateRequest(ProductDiscountRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount request is required"
            );
        }

        if (request.productId() == null || request.productId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid product ID is required"
            );
        }

        if (request.startsAt() == null || request.endsAt() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount start and end dates are required"
            );
        }

        if (!request.startsAt().isBefore(request.endsAt())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount start date must be before end date"
            );
        }

        if (request.discountValue() == null
                || request.discountValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount value must be greater than zero"
            );
        }

        if (request.discountType() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount type is required"
            );
        }
    }

    private void validateProduct(
            Product product,
            DiscountType type,
            BigDecimal value
    ) {
        if (product.getPriceStatus() != ProductPriceStatus.AVAILABLE
                || product.getPrice() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount cannot be applied to a TBA product"
            );
        }

        if (product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Discount cannot be applied to a zero-priced product"
            );
        }

        if (type == DiscountType.PERCENTAGE
                && value.compareTo(new BigDecimal("100")) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Percentage discount cannot exceed 100"
            );
        }

        if (type == DiscountType.FIXED_AMOUNT
                && value.compareTo(product.getPrice()) >= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Fixed discount must be less than the product price"
            );
        }
    }

    // =========================================================
    // APPLY REQUEST
    // =========================================================

    private void notifyPromotion(ProductDiscount discount, User admin) {
        if (discount.getStatus() != DiscountStatus.ENABLED) return;
        LocalDateTime now = LocalDateTime.now();
        boolean activeNow = discount.getStartsAt() != null && discount.getEndsAt() != null
                && !now.isBefore(discount.getStartsAt()) && now.isBefore(discount.getEndsAt());
        String title = activeNow ? "New offer available" : "Upcoming product offer";
        String message = activeNow
                ? "A limited-time discount is now available on " + discount.getProduct().getName() + "."
                : "A limited-time discount is scheduled for " + discount.getProduct().getName() + " starting " + discount.getStartsAt() + ".";
        appNotificationService.notifyRole("CUSTOMER", admin.getId(), "PROMOTION", title, message,
                "/products/" + discount.getProduct().getId(),
                "product-discount:" + discount.getId() + ":" + discount.getStartsAt());
    }

    private void applyRequest(
            ProductDiscount discount,
            ProductDiscountRequest request
    ) {
        discount.setDiscountType(request.discountType());
        discount.setDiscountValue(request.discountValue());
        discount.setStartsAt(request.startsAt());
        discount.setEndsAt(request.endsAt());
    }

    // =========================================================
    // RESPONSE MAPPER
    // =========================================================

    private ProductDiscountResponse toResponse(
            ProductDiscount discount
    ) {
        Product product = discount.getProduct();

        BigDecimal originalPrice = product.getPrice();
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal discountedPrice = originalPrice;
        BigDecimal percentage = BigDecimal.ZERO;

        LocalDateTime now = LocalDateTime.now();

        boolean currentlyActive =
                discount.getStatus() == DiscountStatus.ENABLED
                && discount.getStartsAt() != null
                && discount.getEndsAt() != null
                && !now.isBefore(discount.getStartsAt())
                && now.isBefore(discount.getEndsAt())
                && originalPrice != null
                && product.getPriceStatus() == ProductPriceStatus.AVAILABLE;

        if (originalPrice != null && currentlyActive) {

            if (discount.getDiscountType() == DiscountType.PERCENTAGE) {
                discountAmount = originalPrice
                        .multiply(discount.getDiscountValue())
                        .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            } else {
                discountAmount = discount.getDiscountValue();
            }

            discountAmount = discountAmount.min(originalPrice);

            discountedPrice = originalPrice.subtract(discountAmount)
                    .setScale(2, RoundingMode.HALF_UP);

            if (originalPrice.compareTo(BigDecimal.ZERO) > 0) {
                percentage = discountAmount
                        .multiply(new BigDecimal("100"))
                        .divide(originalPrice, 2, RoundingMode.HALF_UP);
            }
        }

        return new ProductDiscountResponse(
                discount.getId(),
                product.getId(),
                product.getName(),
                product.getSku(),
                discount.getDiscountType(),
                discount.getDiscountValue(),
                originalPrice,
                discountAmount,
                discountedPrice,
                percentage,
                discount.getStartsAt(),
                discount.getEndsAt(),
                discount.getStatus(),
                currentlyActive,
                discount.getCreatedAt(),
                discount.getUpdatedAt()
        );
    }
}
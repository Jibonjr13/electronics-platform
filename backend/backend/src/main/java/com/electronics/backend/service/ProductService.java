package com.electronics.backend.service;

import com.electronics.backend.dto.ProductRequest;
import com.electronics.backend.dto.ProductResponse;
import com.electronics.backend.dto.ProductSpecificationResponse;
import com.electronics.backend.dto.ProductUpdateRequest;
import com.electronics.backend.dto.ProductPatchRequest;
import com.electronics.backend.dto.ProductPageResponse;
import com.electronics.backend.dto.ProductImageResponse;

import com.electronics.backend.enums.ProductPriceStatus;

import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductImage;
import com.electronics.backend.entity.ProductSpecification;
import com.electronics.backend.entity.SpecificationOption;
import com.electronics.backend.entity.Category;
import com.electronics.backend.entity.Brand;

import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.ProductSpecificationRepository;
import com.electronics.backend.repository.ProductImageRepository;
import com.electronics.backend.repository.CategoryRepository;
import com.electronics.backend.repository.BrandRepository;

import com.electronics.backend.specification.ProductSearchSpecification;

import tools.jackson.databind.JsonNode;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.electronics.backend.entity.ProductDiscount;
import com.electronics.backend.entity.FlashSaleItem;
import com.electronics.backend.enums.DiscountStatus;
import com.electronics.backend.enums.DiscountType;
import com.electronics.backend.repository.ProductDiscountRepository;
import com.electronics.backend.repository.FlashSaleItemRepository;

import java.math.RoundingMode;
import java.time.LocalDateTime;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ProductSpecificationRepository productSpecificationRepository;
    private final ProductDiscountRepository productDiscountRepository;
    private final FlashSaleItemRepository flashSaleItemRepository;
    private final AppNotificationService appNotificationService;

    public ProductService(
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            ProductSpecificationRepository productSpecificationRepository,
            ProductDiscountRepository productDiscountRepository,
            FlashSaleItemRepository flashSaleItemRepository,
            AppNotificationService appNotificationService) {

        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.productSpecificationRepository = productSpecificationRepository;
        this.productDiscountRepository = productDiscountRepository;
        this.flashSaleItemRepository = flashSaleItemRepository;
        this.appNotificationService = appNotificationService;
    }

    // =========================================================
    // CREATE PRODUCT
    // =========================================================

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {

        if (productRepository.existsBySlug(request.slug())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product slug already exists"
            );
        }

        if (productRepository.existsBySku(request.sku())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product SKU already exists"
            );
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        if (!category.isActive()) {
            throw invalidField(
                    "Cannot add product to an inactive category"
            );
        }

        Brand brand = brandRepository.findById(request.brandId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Brand not found"
                ));

        if (!brand.isActive()) {
            throw invalidField(
                    "Cannot add product to an inactive brand"
            );
        }

        Product product = new Product();

        product.setName(request.name());
        product.setSlug(request.slug());
        product.setSku(request.sku());
        product.setDescription(request.description());

        product.setPriceStatus(request.priceStatus());
        product.setPrice(request.price());

        product.setStockQuantity(request.stockQuantity());
        product.setCategory(category);
        product.setBrand(brand);

        Product savedProduct = productRepository.saveAndFlush(product);

        synchronizePrimaryImage(
                savedProduct,
                request.imageUrl()
        );

        Product finalProduct = productRepository.save(savedProduct);
        if (finalProduct.isActive()) notifyProductPublished(finalProduct);

        return toProductResponse(finalProduct);
    }

    // =========================================================
    // PUBLIC PRODUCT APIs
    // =========================================================

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {

        List<Product> products = productRepository.findAll()
                .stream()
                .filter(Product::isActive)
                .toList();

        return toProductResponses(products);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        if (!product.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        return toProductResponses(
                List.of(product),
                true
        ).get(0);
    }

    // =========================================================
    // ADMIN PRODUCT APIs
    // =========================================================

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProductsForAdmin() {

        return toProductResponses(
                productRepository.findAll()
        );
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductByIdForAdmin(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        return toProductResponses(
                List.of(product),
                true
        ).get(0);
    }

    // =========================================================
    // UPDATE PRODUCT (PUT)
    // =========================================================

    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductUpdateRequest request) {

        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));
        boolean wasActive = product.isActive();

        if (!product.getSlug().equals(request.slug())
                && productRepository.existsBySlug(request.slug())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product slug already exists"
            );
        }

        if (!product.getSku().equals(request.sku())
                && productRepository.existsBySku(request.sku())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Product SKU already exists"
            );
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        if (!category.isActive()) {
            throw invalidField("Cannot assign an inactive category");
        }

        Brand brand = brandRepository.findById(request.brandId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Brand not found"
                ));

        if (!brand.isActive()) {
            throw invalidField("Cannot assign an inactive brand");
        }

        product.setName(request.name());
        product.setSlug(request.slug());
        product.setSku(request.sku());
        product.setDescription(request.description());

        product.setPriceStatus(request.priceStatus());
        product.setPrice(request.price());

        product.setStockQuantity(request.stockQuantity());
        product.setCategory(category);
        product.setBrand(brand);
        product.setActive(request.isActive());

        synchronizePrimaryImage(
                product,
                request.imageUrl()
        );

        Product savedProduct = productRepository.save(product);
        if (!wasActive && savedProduct.isActive()) notifyProductPublished(savedProduct);

        return toProductResponse(savedProduct);
    }

    // =========================================================
    // PATCH PRODUCT
    // =========================================================

    @Transactional
    public ProductResponse patchProduct(
            Long id,
            ProductPatchRequest request) {

        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        boolean wasActive = product.isActive();
        Map<String, JsonNode> fields = request.getFields();

        if (fields == null || fields.isEmpty()) {
            throw invalidField("At least one field is required");
        }

        Set<String> allowedFields = Set.of(
                "name",
                "slug",
                "sku",
                "description",
                "price",
                "priceStatus",
                "stockQuantity",
                "imageUrl",
                "categoryId",
                "brandId",
                "isActive"
        );

        for (String field : fields.keySet()) {
            if (!allowedFields.contains(field)) {
                throw invalidField("Unknown field: " + field);
            }
        }

        if (fields.containsKey("name")) {
            product.setName(readText(fields, "name", 200));
        }

        if (fields.containsKey("slug")) {

            String slug = readText(fields, "slug", 220);

            if (!product.getSlug().equals(slug)
                    && productRepository.existsBySlug(slug)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product slug already exists"
                );
            }

            product.setSlug(slug);
        }

        if (fields.containsKey("sku")) {

            String sku = readText(fields, "sku", 100);

            if (!product.getSku().equals(sku)
                    && productRepository.existsBySku(sku)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product SKU already exists"
                );
            }

            product.setSku(sku);
        }

        if (fields.containsKey("description")) {
            product.setDescription(
                    readNullableText(fields, "description")
            );
        }

        if (fields.containsKey("imageUrl")) {

            String imageUrl = readNullableText(fields, "imageUrl");

            if (imageUrl != null && imageUrl.length() > 500) {
                throw invalidField(
                        "imageUrl cannot exceed 500 characters"
                );
            }

            synchronizePrimaryImage(product, imageUrl);
        }

        // PRICE AND PRICE STATUS

        boolean priceProvided = fields.containsKey("price");
        boolean priceStatusProvided = fields.containsKey("priceStatus");

        ProductPriceStatus finalPriceStatus = product.getPriceStatus();
        BigDecimal finalPrice = product.getPrice();

        if (priceStatusProvided) {

            JsonNode value = fields.get("priceStatus");

            if (value == null || !value.isString()) {
                throw invalidField(
                        "priceStatus must be AVAILABLE or TBA"
                );
            }

            try {
                finalPriceStatus = ProductPriceStatus.valueOf(
                        value.stringValue().trim().toUpperCase()
                );
            } catch (IllegalArgumentException ex) {
                throw invalidField("Invalid priceStatus");
            }
        }

        if (priceProvided) {

            JsonNode value = fields.get("price");

            if (value == null || value.isNull()) {
                finalPrice = null;

            } else if (value.isNumber()) {

                finalPrice = value.decimalValue();

                if (finalPrice.signum() < 0
                        || finalPrice.scale() > 2
                        || finalPrice.precision() - finalPrice.scale() > 10) {

                    throw invalidField("Invalid price");
                }

            } else {
                throw invalidField("price must be a number or null");
            }
        }

        if (finalPriceStatus == ProductPriceStatus.TBA) {

            if (priceProvided
                    && fields.get("price") != null
                    && !fields.get("price").isNull()) {

                throw invalidField(
                        "TBA products must have a null price"
                );
            }

            finalPrice = null;
        }

        if (finalPriceStatus == ProductPriceStatus.AVAILABLE) {

            if (finalPrice == null || finalPrice.signum() < 0) {
                throw invalidField(
                        "AVAILABLE products require a non-negative price"
                );
            }
        }

        product.setPriceStatus(finalPriceStatus);
        product.setPrice(finalPrice);

        // STOCK QUANTITY

        if (fields.containsKey("stockQuantity")) {

            JsonNode value = fields.get("stockQuantity");

            if (value == null
                    || !value.isIntegralNumber()
                    || !value.canConvertToInt()
                    || value.intValue() < 0) {

                throw invalidField(
                        "stockQuantity must be a non-negative integer"
                );
            }

            product.setStockQuantity(value.intValue());
        }

        // CATEGORY

        if (fields.containsKey("categoryId")) {

            Long categoryId = readPositiveId(fields, "categoryId");

            Category category = categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Category not found"
                    ));

            if (!category.isActive()) {
                throw invalidField("Category is inactive");
            }

            product.setCategory(category);
        }

        // BRAND

        if (fields.containsKey("brandId")) {

            Long brandId = readPositiveId(fields, "brandId");

            Brand brand = brandRepository.findById(brandId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Brand not found"
                    ));

            if (!brand.isActive()) {
                throw invalidField("Brand is inactive");
            }

            product.setBrand(brand);
        }

        // ACTIVE STATUS

        if (fields.containsKey("isActive")) {

            JsonNode value = fields.get("isActive");

            if (value == null || !value.isBoolean()) {
                throw invalidField("isActive must be true or false");
            }

            product.setActive(value.booleanValue());
        }

        Product savedProduct = productRepository.save(product);
        if (!wasActive && savedProduct.isActive()) notifyProductPublished(savedProduct);

        return toProductResponse(savedProduct);
    }

    // =========================================================
    private void notifyProductPublished(Product product) {
        appNotificationService.notifyRoleInAppOnly("CUSTOMER", null, "PRODUCT_PUBLISHED", "New product available",
                product.getName() + " is now available in the store.", "/products/" + product.getId(),
                "product-published:" + product.getId());
    }

    // DELETE PRODUCT (SOFT DELETE)
    // =========================================================

    @Transactional
    public void deleteProduct(Long id) {

        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        product.setActive(false);

        productRepository.save(product);
    }

    // =========================================================
    // PRIMARY IMAGE SYNCHRONIZATION
    // =========================================================

    private void synchronizePrimaryImage(
            Product product,
            String requestedImageUrl) {

        String imageUrl = requestedImageUrl == null
                ? null
                : requestedImageUrl.trim();

        if (imageUrl != null && imageUrl.isEmpty()) {
            imageUrl = null;
        }

        if (imageUrl != null && imageUrl.length() > 500) {
            throw invalidField(
                    "imageUrl cannot exceed 500 characters"
            );
        }

        List<ProductImage> images =
                productImageRepository
                        .findByProductIdOrderByDisplayOrderAscIdAsc(
                                product.getId()
                        );

        ProductImage primaryImage = images.stream()
                .filter(ProductImage::isPrimary)
                .findFirst()
                .orElse(null);

        if (imageUrl != null) {

            if (primaryImage != null) {

                primaryImage.setImageUrl(imageUrl);

                productImageRepository.saveAndFlush(primaryImage);

            } else if (!images.isEmpty()) {

                ProductImage firstImage = images.get(0);

                firstImage.setImageUrl(imageUrl);
                firstImage.setPrimary(true);

                productImageRepository.saveAndFlush(firstImage);

            } else {

                ProductImage newImage = new ProductImage();

                newImage.setProduct(product);
                newImage.setImageUrl(imageUrl);
                newImage.setAltText(
                        product.getName() + " - Main Image"
                );
                newImage.setDisplayOrder(0);
                newImage.setPrimary(true);

                productImageRepository.saveAndFlush(newImage);
            }

            product.setImageUrl(imageUrl);

            return;
        }

        if (primaryImage != null) {

            productImageRepository.delete(primaryImage);
            productImageRepository.flush();
        }

        List<ProductImage> remainingImages =
                productImageRepository
                        .findByProductIdOrderByDisplayOrderAscIdAsc(
                                product.getId()
                        );

        if (!remainingImages.isEmpty()) {

            ProductImage nextPrimary = remainingImages.get(0);

            nextPrimary.setPrimary(true);

            productImageRepository.saveAndFlush(nextPrimary);

            product.setImageUrl(nextPrimary.getImageUrl());

        } else {

            product.setImageUrl(null);
        }
    }

    // =========================================================
    // PATCH VALIDATION HELPERS
    // =========================================================

    private String readText(
            Map<String, JsonNode> fields,
            String field,
            int maxLength) {

        JsonNode value = fields.get(field);

        if (value == null || !value.isString()) {
            throw invalidField(field + " must be a string");
        }

        String text = value.stringValue();

        if (text.isBlank() || text.length() > maxLength) {
            throw invalidField(
                    field + " must not be blank and cannot exceed "
                            + maxLength + " characters"
            );
        }

        return text;
    }

    private String readNullableText(
            Map<String, JsonNode> fields,
            String field) {

        JsonNode value = fields.get(field);

        if (value == null || value.isNull()) {
            return null;
        }

        if (!value.isString()) {
            throw invalidField(
                    field + " must be a string or null"
            );
        }

        return value.stringValue();
    }

    private Long readPositiveId(
            Map<String, JsonNode> fields,
            String field) {

        JsonNode value = fields.get(field);

        if (value == null
                || !value.isIntegralNumber()
                || !value.canConvertToLong()
                || value.longValue() <= 0) {

            throw invalidField(
                    field + " must be a positive integer"
            );
        }

        return value.longValue();
    }

    private ResponseStatusException invalidField(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    // =========================================================
    // PRODUCT RESPONSE MAPPING
    // =========================================================

    private ProductResponse toProductResponse(Product product) {

        return toProductResponses(
                List.of(product),
                false
        ).get(0);
    }

    private List<ProductResponse> toProductResponses(
            List<Product> products) {

        return toProductResponses(products, false);
    }

    private List<ProductResponse> toProductResponses(
            List<Product> products,
            boolean includeSpecifications) {

        if (products.isEmpty()) {
            return List.of();
        }

        List<Long> productIds = products.stream()
                .map(Product::getId)
                .toList();

        // Fetch active product discounts in one query.
        LocalDateTime now = LocalDateTime.now();

        List<ProductDiscount> activeDiscounts =
                productDiscountRepository.findActiveDiscounts(
                        productIds,
                        DiscountStatus.ENABLED,
                        now
                );

        Map<Long, ProductDiscount> discountsByProductId = new HashMap<>();

        for (ProductDiscount discount : activeDiscounts) {
            discountsByProductId.put(discount.getProduct().getId(), discount);
        }

        Map<Long, FlashSaleItem> flashSalesByProductId = new HashMap<>();
        flashSaleItemRepository.findActiveByProductIds(productIds, now).stream()
                .filter(item -> item.getQuantityLimit() - item.getReservedQuantity() - item.getSoldQuantity() > 0)
                .filter(item -> productIds.contains(item.getProduct().getId()))
                .forEach(item -> flashSalesByProductId.put(item.getProduct().getId(), item));

        // Fetch all gallery images in one query.
        List<ProductImage> productImages =
                productImageRepository.findAllByProductIds(productIds);

        Map<Long, List<ProductImageResponse>> imagesByProductId =
                new HashMap<>();

        for (ProductImage image : productImages) {

            Long productId = image.getProduct().getId();

            imagesByProductId
                    .computeIfAbsent(productId, key -> new ArrayList<>())
                    .add(toProductImageResponse(image));
        }

        // Fetch specifications only when product details are requested.
        Map<Long, List<ProductSpecificationResponse>>
                specificationsByProductId = new HashMap<>();

        if (includeSpecifications) {

            List<ProductSpecification> specifications =
                    productSpecificationRepository
                            .findAllByProduct_IdIn(productIds);

            for (ProductSpecification specification : specifications) {

                Long productId = specification.getProduct().getId();

                SpecificationOption option = specification.getOption();

                ProductSpecificationResponse response =
                        new ProductSpecificationResponse(
                                specification.getId(),
                                productId,
                                specification.getAttribute().getId(),
                                specification.getAttribute().getName(),
                                specification.getAttribute().getCode(),
                                specification.getAttribute().getUnit(),
                                specification.getTextValue(),
                                specification.getNumberValue(),
                                specification.getBooleanValue(),
                                option != null ? option.getId() : null,
                                option != null ? option.getValue() : null,
                                specification.getCreatedAt(),
                                specification.getUpdatedAt()
                        );

                specificationsByProductId
                        .computeIfAbsent(productId, key -> new ArrayList<>())
                        .add(response);
            }
        }

        return products.stream()
                .map(product -> toProductResponse(
                        product,
                        imagesByProductId.getOrDefault(
                                product.getId(),
                                List.of()
                        ),
                        specificationsByProductId.getOrDefault(
                                product.getId(),
                                List.of()
                        ),
                        discountsByProductId.get(product.getId()),
                        flashSalesByProductId.get(product.getId())
                ))
                .toList();
    }

    private ProductResponse toProductResponse(
                Product product,
                List<ProductImageResponse> images,
                List<ProductSpecificationResponse> specifications,
                ProductDiscount discount,
                FlashSaleItem flashSale) {

        ProductPricing pricing = calculateProductPricing(product, discount, flashSale);

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getSku(),
                product.getDescription(),

                product.getPrice(),
                product.getPriceStatus(),

                pricing.effectivePrice(),
                pricing.discountAmount(),
                pricing.discountPercentage(),
                pricing.discountActive(),
                pricing.flashSaleActive(),
                pricing.flashSaleRemainingQuantity(),
                pricing.flashSaleEndsAt(),

                product.getStockQuantity(),
                product.getImageUrl(),

                product.getCategory().getId(),
                product.getCategory().getName(),

                product.getBrand().getId(),
                product.getBrand().getName(),

                product.isActive(),
                product.getCreatedAt(),
                product.getUpdatedAt(),

                images,
                specifications
        );
        }

    private ProductImageResponse toProductImageResponse(
            ProductImage image) {

        return new ProductImageResponse(
                image.getId(),
                image.getProduct().getId(),
                image.getImageUrl(),
                image.getAltText(),
                image.getDisplayOrder(),
                image.isPrimary(),
                image.getCreatedAt(),
                image.getUpdatedAt()
        );
    }

    // =========================================================
    // PRODUCT SEARCH & FILTERING
    // =========================================================

    @Transactional(readOnly = true)
    public ProductPageResponse searchProducts(
            String keyword,
            Long categoryId,
            Long brandId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStock,
            String sortBy,
            String sortDirection,
            int page,
            int size,
            Map<String, String> specifications) {

        if (minPrice != null
                && minPrice.compareTo(BigDecimal.ZERO) < 0) {

            throw invalidField("Minimum price cannot be negative");
        }

        if (maxPrice != null
                && maxPrice.compareTo(BigDecimal.ZERO) < 0) {

            throw invalidField("Maximum price cannot be negative");
        }

        if (minPrice != null
                && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0) {

            throw invalidField(
                    "Minimum price cannot exceed maximum price"
            );
        }

        if (page < 0) {
            throw invalidField("Page cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw invalidField(
                    "Page size must be between 1 and 100"
            );
        }

        String sortField = switch (
                sortBy == null ? "newest" : sortBy.toLowerCase()
        ) {
            case "price" -> "price";
            case "name" -> "name";
            case "newest" -> "createdAt";
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sortBy value"
            );
        };

        Sort.Direction direction = switch (
                sortDirection == null
                        ? "desc"
                        : sortDirection.toLowerCase()
        ) {
            case "asc" -> Sort.Direction.ASC;
            case "desc" -> Sort.Direction.DESC;
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sortDirection value"
            );
        };

        Sort sort;

        if ("price".equals(sortField)) {

        // Price ordering is handled by ProductSearchSpecification.
        sort = Sort.unsorted();

        } else {

        sort = Sort.by(
                new Sort.Order(direction, sortField),
                new Sort.Order(Sort.Direction.ASC, "id")
        );
        }

        Pageable pageable = PageRequest.of(page, size, sort);
        LocalDateTime searchTime = LocalDateTime.now();

        Set<Long> categoryIds = null;

        if (categoryId != null) {

            Category selectedCategory =
                    categoryRepository.findById(categoryId)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Category not found"
                            ));

            categoryIds = new HashSet<>();

            collectCategoryIds(
                    selectedCategory.getId(),
                    categoryIds
            );
        }

        Page<Product> productPage = productRepository.findAll(
                ProductSearchSpecification.filter(
                        keyword,
                        categoryIds,
                        brandId,
                        minPrice,
                        maxPrice,
                        inStock,
                        specifications,
                        searchTime,
                        "price".equals(sortField)
                                ? direction.name().toLowerCase()
                                : null
                ),
                pageable
        );

        List<ProductResponse> content =
                toProductResponses(productPage.getContent());

        return new ProductPageResponse(
                content,
                productPage.getNumber(),
                productPage.getSize(),
                productPage.getTotalElements(),
                productPage.getTotalPages(),
                productPage.isFirst(),
                productPage.isLast()
        );
    }

    // =========================================================
    // CATEGORY TREE HELPER
    // =========================================================

    private void collectCategoryIds(
            Long parentId,
            Set<Long> categoryIds) {

        if (!categoryIds.add(parentId)) {
            return;
        }

        List<Category> children =
                categoryRepository.findByParentId(parentId);

        for (Category child : children) {
            collectCategoryIds(child.getId(), categoryIds);
        }
    }


    private ProductPricing calculateProductPricing(
                Product product,
                ProductDiscount discount,
                FlashSaleItem flashSale) {

        BigDecimal originalPrice = product.getPrice();

        // TBA products do not have a payable price.
        if (product.getPriceStatus() != ProductPriceStatus.AVAILABLE
                || originalPrice == null) {

                return new ProductPricing(
                        null,
                        null,
                        null,
                        false,
                        false,
                        null,
                        null
                );
        }

        BigDecimal discountAmount = BigDecimal.ZERO.setScale(2);
        BigDecimal discountPercentage = BigDecimal.ZERO.setScale(2);

        boolean discountActive = discount != null;

        if (discountActive) {

                if (discount.getDiscountType() == DiscountType.PERCENTAGE) {

                discountAmount = originalPrice
                        .multiply(discount.getDiscountValue())
                        .divide(
                                new BigDecimal("100"),
                                2,
                                RoundingMode.HALF_UP
                        );

                } else if (discount.getDiscountType() == DiscountType.FIXED_AMOUNT) {

                discountAmount = discount.getDiscountValue()
                        .setScale(2, RoundingMode.HALF_UP);
                }

                // A discount must never reduce the price below zero.
                discountAmount = discountAmount
                        .max(BigDecimal.ZERO)
                        .min(originalPrice);

                discountPercentage = discountAmount
                        .multiply(new BigDecimal("100"))
                        .divide(
                                originalPrice,
                                2,
                                RoundingMode.HALF_UP
                        );
        }

        BigDecimal effectivePrice = originalPrice.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        boolean flashSaleAvailable = flashSale != null
                && flashSale.getQuantityLimit() - flashSale.getReservedQuantity() - flashSale.getSoldQuantity() > 0
                && flashSale.getCampaign().getEndsAt().isAfter(LocalDateTime.now());
        boolean flashSaleActive = flashSaleAvailable && flashSale.getSalePrice().compareTo(effectivePrice) <= 0;
        if (flashSaleActive) {
            effectivePrice = flashSale.getSalePrice().setScale(2, RoundingMode.HALF_UP);
            discountActive = true;
        }
        discountAmount = originalPrice.subtract(effectivePrice).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        discountPercentage = originalPrice.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : discountAmount.multiply(new BigDecimal("100")).divide(originalPrice, 2, RoundingMode.HALF_UP);

        return new ProductPricing(effectivePrice, discountAmount, discountPercentage, discountActive,
                flashSaleActive, flashSaleActive ? Math.max(0, flashSale.getQuantityLimit() - flashSale.getReservedQuantity() - flashSale.getSoldQuantity()) : null,
                flashSaleActive ? flashSale.getCampaign().getEndsAt() : null);
        }

        private record ProductPricing(
                BigDecimal effectivePrice,
                BigDecimal discountAmount,
                BigDecimal discountPercentage,
                boolean discountActive,
                boolean flashSaleActive,
                Integer flashSaleRemainingQuantity,
                LocalDateTime flashSaleEndsAt
        ) {}
}
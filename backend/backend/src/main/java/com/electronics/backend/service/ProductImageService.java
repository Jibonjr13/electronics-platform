
package com.electronics.backend.service;

import com.electronics.backend.dto.ProductImageRequest;
import com.electronics.backend.dto.ProductImageResponse;
import com.electronics.backend.dto.ProductImageUpdateRequest;

import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductImage;

import com.electronics.backend.repository.ProductImageRepository;
import com.electronics.backend.repository.ProductRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ProductImageService {

    private final ProductImageRepository productImageRepository;
    private final ProductRepository productRepository;

    public ProductImageService(
            ProductImageRepository productImageRepository,
            ProductRepository productRepository) {

        this.productImageRepository = productImageRepository;
        this.productRepository = productRepository;
    }

    // Public: Get Product Images
    @Transactional(readOnly = true)
    public List<ProductImageResponse> getProductImages(Long productId) {

        Product product = productRepository.findById(productId)
            .orElseThrow(() -> notFound("Product not found"));

        if (!product.isActive()) {
            throw notFound("Product not found");
        }

        return productImageRepository
            .findByProductIdOrderByDisplayOrderAscIdAsc(productId)
            .stream()
            .map(this::toResponse)
            .toList();
    }

    // Admin: Get Product Images (Active + Inactive Product)
    @Transactional(readOnly = true)
    public List<ProductImageResponse> getProductImagesForAdmin(
            Long productId) {

        requireProduct(productId);

        return productImageRepository
            .findByProductIdOrderByDisplayOrderAscIdAsc(productId)
            .stream()
            .map(this::toResponse)
            .toList();
    }

    // Admin: Add Product Image
    @Transactional
    public ProductImageResponse addProductImage(
            Long productId,
            ProductImageRequest request) {

        Product product = lockProduct(productId);

        List<ProductImage> existingImages =
            productImageRepository
                .findByProductIdOrderByDisplayOrderAscIdAsc(productId);

        boolean makePrimary =
            existingImages.isEmpty()
            || Boolean.TRUE.equals(request.isPrimary());

        if (makePrimary) {
            clearCurrentPrimary(productId);
        }

        ProductImage image = new ProductImage();

        image.setProduct(product);
        image.setImageUrl(request.imageUrl().trim());
        image.setAltText(normalizeAltText(request.altText()));
        image.setDisplayOrder(
            request.displayOrder() == null
                ? 0
                : request.displayOrder()
        );
        image.setPrimary(makePrimary);

        ProductImage savedImage =
            productImageRepository.saveAndFlush(image);

        if (makePrimary) {
            product.setImageUrl(savedImage.getImageUrl());
            productRepository.save(product);
        }

        return toResponse(savedImage);
    }

    // Admin: Update Product Image
    @Transactional
    public ProductImageResponse updateProductImage(
            Long productId,
            Long imageId,
            ProductImageUpdateRequest request) {

        Product product = lockProduct(productId);

        ProductImage image = findImage(productId, imageId);

        image.setImageUrl(request.imageUrl().trim());
        image.setAltText(normalizeAltText(request.altText()));
        image.setDisplayOrder(request.displayOrder());

        ProductImage savedImage =
            productImageRepository.saveAndFlush(image);

        if (image.isPrimary()) {
            product.setImageUrl(savedImage.getImageUrl());
            productRepository.save(product);
        }

        return toResponse(savedImage);
    }

    // Admin: Set Primary Image
    @Transactional
    public ProductImageResponse setPrimaryImage(
            Long productId,
            Long imageId) {

        Product product = lockProduct(productId);

        ProductImage image = findImage(productId, imageId);

        if (!image.isPrimary()) {

            clearCurrentPrimary(productId);

            image.setPrimary(true);

            productImageRepository.saveAndFlush(image);
        }

        product.setImageUrl(image.getImageUrl());
        productRepository.save(product);

        return toResponse(image);
    }

    // Admin: Delete Product Image
    @Transactional
    public void deleteProductImage(
            Long productId,
            Long imageId) {

        Product product = lockProduct(productId);

        ProductImage image = findImage(productId, imageId);

        boolean wasPrimary = image.isPrimary();

        productImageRepository.delete(image);
        productImageRepository.flush();

        if (wasPrimary) {

            List<ProductImage> remainingImages =
                productImageRepository
                    .findByProductIdOrderByDisplayOrderAscIdAsc(
                        productId
                    );

            if (remainingImages.isEmpty()) {

                product.setImageUrl(null);

            } else {

                ProductImage newPrimary = remainingImages.get(0);

                newPrimary.setPrimary(true);

                productImageRepository.saveAndFlush(newPrimary);

                product.setImageUrl(newPrimary.getImageUrl());
            }

            productRepository.save(product);
        }
    }

    // Admin: Reorder Product Images
    @Transactional
    public List<ProductImageResponse> reorderProductImages(
            Long productId,
            List<Long> imageIds) {

        lockProduct(productId);

        if (imageIds == null || imageIds.isEmpty()) {
            throw invalidField("Image IDs are required");
        }

        if (imageIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw invalidField("Image IDs must be positive");
        }

        Set<Long> requestedIds = new HashSet<>(imageIds);

        if (requestedIds.size() != imageIds.size()) {
            throw invalidField("Duplicate image IDs are not allowed");
        }

        List<ProductImage> images =
            productImageRepository
                .findByProductIdOrderByDisplayOrderAscIdAsc(productId);

        if (images.size() != imageIds.size()) {
            throw invalidField(
                "All product image IDs must be included"
            );
        }

        Set<Long> existingIds = images.stream()
            .map(ProductImage::getId)
            .collect(java.util.stream.Collectors.toSet());

        if (!existingIds.equals(requestedIds)) {
            throw invalidField(
                "One or more image IDs do not belong to this product"
            );
        }

        java.util.Map<Long, ProductImage> imageMap =
            images.stream().collect(
                java.util.stream.Collectors.toMap(
                    ProductImage::getId,
                    image -> image
                )
            );

        for (int index = 0; index < imageIds.size(); index++) {

            ProductImage image = imageMap.get(imageIds.get(index));

            image.setDisplayOrder(index);
        }

        productImageRepository.saveAllAndFlush(images);

        return images.stream()
            .sorted(
                java.util.Comparator
                    .comparing(ProductImage::getDisplayOrder)
                    .thenComparing(ProductImage::getId)
            )
            .map(this::toResponse)
            .toList();
    }

    // Lock Product Row Before Gallery Modification
    private Product lockProduct(Long productId) {

        return productRepository.findByIdForUpdate(productId)
            .orElseThrow(() -> notFound("Product not found"));
    }

    // Find Product
    private Product requireProduct(Long productId) {

        return productRepository.findById(productId)
            .orElseThrow(() -> notFound("Product not found"));
    }

    // Find Image Belonging to Product
    private ProductImage findImage(
            Long productId,
            Long imageId) {

        return productImageRepository
            .findByIdAndProductId(imageId, productId)
            .orElseThrow(() -> notFound("Product image not found"));
    }

    // Remove Existing Primary Image
    private void clearCurrentPrimary(Long productId) {

        productImageRepository
            .findByProductIdAndIsPrimaryTrue(productId)
            .ifPresent(currentPrimary -> {

                currentPrimary.setPrimary(false);

                productImageRepository.saveAndFlush(currentPrimary);
            });
    }

    // Normalize Optional Alt Text
    private String normalizeAltText(String altText) {

        if (altText == null || altText.isBlank()) {
            return null;
        }

        return altText.trim();
    }

    // Entity to Response DTO
    private ProductImageResponse toResponse(ProductImage image) {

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

    private ResponseStatusException notFound(String message) {

        return new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            message
        );
    }

    private ResponseStatusException invalidField(String message) {

        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            message
        );
    }
}

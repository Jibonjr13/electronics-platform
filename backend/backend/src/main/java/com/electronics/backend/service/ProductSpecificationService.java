package com.electronics.backend.service;

import com.electronics.backend.dto.ProductSpecificationRequest;
import com.electronics.backend.dto.ProductSpecificationResponse;

import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductSpecification;
import com.electronics.backend.entity.SpecificationAttribute;
import com.electronics.backend.entity.SpecificationOption;

import com.electronics.backend.repository.CategorySpecificationRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.ProductSpecificationRepository;
import com.electronics.backend.repository.SpecificationAttributeRepository;
import com.electronics.backend.repository.SpecificationOptionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class ProductSpecificationService {

    private final ProductSpecificationRepository productSpecificationRepository;
    private final ProductRepository productRepository;
    private final SpecificationAttributeRepository attributeRepository;
    private final SpecificationOptionRepository optionRepository;
    private final CategorySpecificationRepository categorySpecificationRepository;

    public ProductSpecificationService(
            ProductSpecificationRepository productSpecificationRepository,
            ProductRepository productRepository,
            SpecificationAttributeRepository attributeRepository,
            SpecificationOptionRepository optionRepository,
            CategorySpecificationRepository categorySpecificationRepository
    ) {
        this.productSpecificationRepository = productSpecificationRepository;
        this.productRepository = productRepository;
        this.attributeRepository = attributeRepository;
        this.optionRepository = optionRepository;
        this.categorySpecificationRepository = categorySpecificationRepository;
    }

    public ProductSpecificationResponse create(ProductSpecificationRequest request) {

        Product product = findActiveProduct(request.productId());
        SpecificationAttribute attribute = findActiveAttribute(request.attributeId());

        validateCategoryAssignment(product, attribute);

        if (productSpecificationRepository.existsByProduct_IdAndAttribute_Id(
                product.getId(), attribute.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This specification already exists for the product"
            );
        }

        ProductSpecification specification = new ProductSpecification();

        specification.setProduct(product);
        specification.setAttribute(attribute);

        applyValue(specification, attribute, request);

        return toResponse(productSpecificationRepository.save(specification));
    }

    @Transactional(readOnly = true)
    public List<ProductSpecificationResponse> getByProduct(Long productId) {

        findActiveProduct(productId);

        return productSpecificationRepository.findAllByProduct_Id(productId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductSpecificationResponse getById(Long id) {

        return toResponse(findById(id));
    }

    public ProductSpecificationResponse update(
            Long id,
            ProductSpecificationRequest request
    ) {

        ProductSpecification specification = findById(id);

        Product product = findActiveProduct(request.productId());
        SpecificationAttribute attribute = findActiveAttribute(request.attributeId());

        validateCategoryAssignment(product, attribute);

        if (productSpecificationRepository.existsByProduct_IdAndAttribute_Id(
                product.getId(), attribute.getId())
                && (!specification.getProduct().getId().equals(product.getId())
                || !specification.getAttribute().getId().equals(attribute.getId()))) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This specification already exists for the product"
            );
        }

        specification.setProduct(product);
        specification.setAttribute(attribute);

        applyValue(specification, attribute, request);

        return toResponse(productSpecificationRepository.save(specification));
    }

    public void delete(Long id) {

        ProductSpecification specification = findById(id);

        productSpecificationRepository.delete(specification);
    }

    private void applyValue(
            ProductSpecification specification,
            SpecificationAttribute attribute,
            ProductSpecificationRequest request
    ) {

        int suppliedValues = 0;

        if (request.textValue() != null) suppliedValues++;
        if (request.numberValue() != null) suppliedValues++;
        if (request.booleanValue() != null) suppliedValues++;
        if (request.optionId() != null) suppliedValues++;

        if (suppliedValues != 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Exactly one specification value must be provided"
            );
        }

        specification.setTextValue(null);
        specification.setNumberValue(null);
        specification.setBooleanValue(null);
        specification.setOption(null);

        switch (attribute.getDataType()) {

            case TEXT -> {
                if (request.textValue() == null || request.textValue().isBlank()) {
                    throw invalidValueType();
                }

                String value = request.textValue().trim();

                if (value.length() > 1000) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Text value cannot exceed 1000 characters"
                    );
                }

                specification.setTextValue(value);
            }

            case NUMBER -> {
                if (request.numberValue() == null) {
                    throw invalidValueType();
                }

                specification.setNumberValue(request.numberValue());
            }

            case BOOLEAN -> {
                if (request.booleanValue() == null) {
                    throw invalidValueType();
                }

                specification.setBooleanValue(request.booleanValue());
            }

            case OPTION -> {
                if (request.optionId() == null) {
                    throw invalidValueType();
                }

                SpecificationOption option = optionRepository.findById(request.optionId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Specification option not found"
                        ));

                if (!option.getAttribute().getId().equals(attribute.getId())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Selected option does not belong to this attribute"
                    );
                }

                specification.setOption(option);
            }
        }
    }

    private void validateCategoryAssignment(
            Product product,
            SpecificationAttribute attribute
    ) {

        Long categoryId = product.getCategory().getId();

        if (!categorySpecificationRepository
                .existsByCategory_IdAndAttribute_Id(categoryId, attribute.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This specification is not assigned to the product category"
            );
        }
    }

    private Product findActiveProduct(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"
                ));

        if (!product.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Specifications cannot be assigned to inactive products"
            );
        }

        return product;
    }

    private SpecificationAttribute findActiveAttribute(Long id) {

        SpecificationAttribute attribute = attributeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Specification attribute not found"
                ));

        if (!attribute.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inactive attributes cannot be assigned to products"
            );
        }

        return attribute;
    }

    private ProductSpecification findById(Long id) {

        return productSpecificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product specification not found"
                ));
    }

    private ResponseStatusException invalidValueType() {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Provided value does not match the specification data type"
        );
    }

    private ProductSpecificationResponse toResponse(
            ProductSpecification specification
    ) {

        SpecificationOption option = specification.getOption();

        return new ProductSpecificationResponse(
                specification.getId(),
                specification.getProduct().getId(),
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
    }
}
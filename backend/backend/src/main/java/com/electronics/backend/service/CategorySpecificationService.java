package com.electronics.backend.service;

import com.electronics.backend.dto.CategorySpecificationRequest;
import com.electronics.backend.dto.CategorySpecificationResponse;
import com.electronics.backend.entity.Category;
import com.electronics.backend.entity.CategorySpecification;
import com.electronics.backend.entity.SpecificationAttribute;
import com.electronics.backend.repository.CategoryRepository;
import com.electronics.backend.repository.CategorySpecificationRepository;
import com.electronics.backend.repository.SpecificationAttributeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CategorySpecificationService {

    private final CategorySpecificationRepository categorySpecificationRepository;
    private final CategoryRepository categoryRepository;
    private final SpecificationAttributeRepository attributeRepository;

    public CategorySpecificationService(
            CategorySpecificationRepository categorySpecificationRepository,
            CategoryRepository categoryRepository,
            SpecificationAttributeRepository attributeRepository
    ) {
        this.categorySpecificationRepository = categorySpecificationRepository;
        this.categoryRepository = categoryRepository;
        this.attributeRepository = attributeRepository;
    }

    public CategorySpecificationResponse create(CategorySpecificationRequest request) {

        Category category = findActiveCategory(request.categoryId());
        SpecificationAttribute attribute = findActiveAttribute(request.attributeId());

        if (categorySpecificationRepository.existsByCategory_IdAndAttribute_Id(
                category.getId(), attribute.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This specification is already assigned to the category"
            );
        }

        CategorySpecification categorySpecification = new CategorySpecification();

        categorySpecification.setCategory(category);
        categorySpecification.setAttribute(attribute);
        categorySpecification.setRequired(request.isRequired());
        categorySpecification.setSortOrder(request.sortOrder());

        return toResponse(categorySpecificationRepository.save(categorySpecification));
    }

    @Transactional(readOnly = true)
    public List<CategorySpecificationResponse> getByCategory(Long categoryId) {

        findActiveCategory(categoryId);

        return categorySpecificationRepository
                .findAllByCategory_IdOrderBySortOrderAsc(categoryId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategorySpecificationResponse getById(Long id) {

        CategorySpecification specification = findById(id);

        return toResponse(specification);
    }

    public CategorySpecificationResponse update(
            Long id,
            CategorySpecificationRequest request
    ) {

        CategorySpecification specification = findById(id);

        Category category = findActiveCategory(request.categoryId());
        SpecificationAttribute attribute = findActiveAttribute(request.attributeId());

        if (categorySpecificationRepository
                .existsByCategory_IdAndAttribute_IdAndIdNot(
                        category.getId(),
                        attribute.getId(),
                        id
                )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This specification is already assigned to the category"
            );
        }

        specification.setCategory(category);
        specification.setAttribute(attribute);
        specification.setRequired(request.isRequired());
        specification.setSortOrder(request.sortOrder());

        return toResponse(categorySpecificationRepository.save(specification));
    }

    public void delete(Long id) {

        CategorySpecification specification = findById(id);

        categorySpecificationRepository.delete(specification);
    }

    private CategorySpecification findById(Long id) {

        return categorySpecificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category specification not found"
                ));
    }

    private Category findActiveCategory(Long id) {

        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        if (!category.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inactive categories cannot be assigned specifications"
            );
        }

        return category;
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
                    "Inactive attributes cannot be assigned to categories"
            );
        }

        return attribute;
    }

    private CategorySpecificationResponse toResponse(
            CategorySpecification specification
    ) {

        return new CategorySpecificationResponse(
                specification.getId(),
                specification.getCategory().getId(),
                specification.getCategory().getName(),
                specification.getAttribute().getId(),
                specification.getAttribute().getName(),
                specification.getAttribute().getCode(),
                specification.isRequired(),
                specification.getSortOrder()
        );
    }
}
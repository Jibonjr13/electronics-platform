package com.electronics.backend.service;

import com.electronics.backend.dto.CategoryRequest;
import com.electronics.backend.dto.CategoryResponse;
import com.electronics.backend.dto.CategoryUpdateRequest;
import com.electronics.backend.entity.Category;
import com.electronics.backend.repository.CategoryRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {

        if (categoryRepository.existsBySlug(request.slug())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Category slug already exists"
            );
        }

        Category category = new Category();

        category.setName(request.name());
        category.setSlug(request.slug());
        category.setDescription(request.description());
        category.setImageUrl(request.imageUrl());

        if (request.parentId() != null) {
            Category parent = categoryRepository.findById(request.parentId())
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Parent category not found"
                ));

            category.setParent(parent);
        }

        Category savedCategory = categoryRepository.save(category);

        return toCategoryResponse(savedCategory);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {

        return categoryRepository.findByParentIsNull()
            .stream()
            .map(this::toCategoryResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {

        Category category = categoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Category not found"
            ));

        return toCategoryResponse(category);
    }

    private CategoryResponse toCategoryResponse(Category category) {

        List<CategoryResponse> children = category.getChildren()
            .stream()
            .map(this::toCategoryResponse)
            .toList();

        return new CategoryResponse(
            category.getId(),
            category.getName(),
            category.getSlug(),
            category.getDescription(),
            category.getParent() != null
                ? category.getParent().getId()
                : null,
            category.getImageUrl(),
            category.isActive(),
            children,
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }



    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryUpdateRequest request) {

        Category category = categoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Category not found"
            ));

        if (!category.getSlug().equals(request.slug())
                && categoryRepository.existsBySlug(request.slug())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Category slug already exists"
            );
        }

        category.setName(request.name());
        category.setSlug(request.slug());
        category.setDescription(request.description());
        category.setImageUrl(request.imageUrl());

        if (request.isActive() != null) {
            category.setActive(request.isActive());
        }

        if (request.parentId() != null) {

            if (request.parentId().equals(id)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Category cannot be its own parent"
                );
            }

            Category parent = categoryRepository.findById(request.parentId())
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Parent category not found"
                ));

            category.setParent(parent);
        } else {
            category.setParent(null);
        }

        return toCategoryResponse(categoryRepository.save(category));
    }


    @Transactional
    public void deleteCategory(Long id) {

        Category category = categoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Category not found"
            ));

        if (!category.getChildren().isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Cannot delete category with subcategories"
            );
        }

        categoryRepository.delete(category);
    }
}
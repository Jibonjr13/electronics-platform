package com.electronics.backend.service;

import com.electronics.backend.dto.BrandRequest;
import com.electronics.backend.dto.BrandResponse;
import com.electronics.backend.dto.BrandUpdateRequest;
import com.electronics.backend.entity.Brand;
import com.electronics.backend.repository.BrandRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class BrandService {

    private final BrandRepository brandRepository;

    public BrandService(BrandRepository brandRepository) {
        this.brandRepository = brandRepository;
    }

    // Create Brand
    @Transactional
    public BrandResponse createBrand(BrandRequest request) {

        if (brandRepository.existsBySlug(request.slug())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Brand slug already exists"
            );
        }

        Brand brand = new Brand();

        brand.setName(request.name());
        brand.setSlug(request.slug());
        brand.setDescription(request.description());
        brand.setLogoUrl(request.logoUrl());

        return toBrandResponse(brandRepository.save(brand));
    }

    // Get All Brands
    @Transactional(readOnly = true)
    public List<BrandResponse> getAllBrands() {

        return brandRepository.findAll()
            .stream()
            .map(this::toBrandResponse)
            .toList();
    }

    // Get Brand By ID
    @Transactional(readOnly = true)
    public BrandResponse getBrandById(Long id) {

        Brand brand = brandRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Brand not found"
            ));

        return toBrandResponse(brand);
    }

    // Update Brand
    @Transactional
    public BrandResponse updateBrand(Long id, BrandUpdateRequest request) {

        Brand brand = brandRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Brand not found"
            ));

        if (!brand.getSlug().equals(request.slug())
                && brandRepository.existsBySlug(request.slug())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Brand slug already exists"
            );
        }

        brand.setName(request.name());
        brand.setSlug(request.slug());
        brand.setDescription(request.description());
        brand.setLogoUrl(request.logoUrl());

        if (request.isActive() != null) {
            brand.setActive(request.isActive());
        }

        return toBrandResponse(brandRepository.save(brand));
    }

    // Delete Brand
    @Transactional
    public void deleteBrand(Long id) {

        Brand brand = brandRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Brand not found"
            ));

        brandRepository.delete(brand);
    }

    // Entity to DTO
    private BrandResponse toBrandResponse(Brand brand) {

        return new BrandResponse(
            brand.getId(),
            brand.getName(),
            brand.getSlug(),
            brand.getDescription(),
            brand.getLogoUrl(),
            brand.isActive(),
            brand.getCreatedAt(),
            brand.getUpdatedAt()
        );
    }
}
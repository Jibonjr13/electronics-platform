
package com.electronics.backend.service;

import com.electronics.backend.dto.SpecificationAttributeRequest;
import com.electronics.backend.dto.SpecificationAttributeResponse;
import com.electronics.backend.entity.SpecificationAttribute;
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
public class SpecificationAttributeService {

    private final SpecificationAttributeRepository attributeRepository;
    private final SpecificationOptionRepository optionRepository;
    private final ProductSpecificationRepository productSpecificationRepository;

    public SpecificationAttributeService(
            SpecificationAttributeRepository attributeRepository,
            SpecificationOptionRepository optionRepository,
            ProductSpecificationRepository productSpecificationRepository) {

        this.attributeRepository = attributeRepository;
        this.optionRepository = optionRepository;
        this.productSpecificationRepository = productSpecificationRepository;
    }

    public SpecificationAttributeResponse create(
            SpecificationAttributeRequest request) {

        if (attributeRepository.existsByCode(request.code())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Specification code already exists"
            );
        }

        SpecificationAttribute attribute = new SpecificationAttribute();

        attribute.setName(request.name().trim());
        attribute.setCode(request.code().trim());
        attribute.setDataType(request.dataType());
        attribute.setUnit(normalizeUnit(request.unit()));
        attribute.setFilterable(request.isFilterable());
        attribute.setComparable(request.isComparable());
        attribute.setActive(true);

        return toResponse(attributeRepository.save(attribute));
    }

    @Transactional(readOnly = true)
    public List<SpecificationAttributeResponse> getAllActive() {

        return attributeRepository.findAllByIsActiveTrue()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SpecificationAttributeResponse getById(Long id) {

        SpecificationAttribute attribute = findAttribute(id);

        return toResponse(attribute);
    }

    public SpecificationAttributeResponse update(
            Long id,
            SpecificationAttributeRequest request) {

        SpecificationAttribute attribute = findAttribute(id);

        if (attributeRepository.existsByCodeAndIdNot(
                request.code(), id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Specification code already exists"
            );
        }

        if (attribute.getDataType() != request.dataType()) {

            boolean hasOptions =
                    optionRepository.existsByAttribute_Id(id);

            boolean hasProductValues =
                    productSpecificationRepository.existsByAttribute_Id(id);

            if (hasOptions || hasProductValues) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Data type cannot be changed after options or product values exist"
                );
            }
        }

        attribute.setName(request.name().trim());
        attribute.setCode(request.code().trim());
        attribute.setDataType(request.dataType());
        attribute.setUnit(normalizeUnit(request.unit()));
        attribute.setFilterable(request.isFilterable());
        attribute.setComparable(request.isComparable());

        return toResponse(attributeRepository.save(attribute));
    }

    public void deactivate(Long id) {

        SpecificationAttribute attribute = findAttribute(id);

        attribute.setActive(false);

        attributeRepository.save(attribute);
    }

    private SpecificationAttribute findAttribute(Long id) {

        return attributeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Specification attribute not found"
                ));
    }

    private String normalizeUnit(String unit) {

        if (unit == null || unit.isBlank()) {
            return null;
        }

        return unit.trim();
    }

    private SpecificationAttributeResponse toResponse(
            SpecificationAttribute attribute) {

        return new SpecificationAttributeResponse(
                attribute.getId(),
                attribute.getName(),
                attribute.getCode(),
                attribute.getDataType(),
                attribute.getUnit(),
                attribute.isFilterable(),
                attribute.isComparable(),
                attribute.isActive(),
                attribute.getCreatedAt(),
                attribute.getUpdatedAt()
        );
    }
}


package com.electronics.backend.service;

import com.electronics.backend.dto.SpecificationOptionRequest;
import com.electronics.backend.dto.SpecificationOptionResponse;
import com.electronics.backend.entity.SpecificationAttribute;
import com.electronics.backend.enums.SpecificationDataType;
import com.electronics.backend.entity.SpecificationOption;
import com.electronics.backend.repository.SpecificationAttributeRepository;
import com.electronics.backend.repository.SpecificationOptionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class SpecificationOptionService {

    private final SpecificationOptionRepository optionRepository;
    private final SpecificationAttributeRepository attributeRepository;

    public SpecificationOptionService(
            SpecificationOptionRepository optionRepository,
            SpecificationAttributeRepository attributeRepository) {

        this.optionRepository = optionRepository;
        this.attributeRepository = attributeRepository;
    }

    public SpecificationOptionResponse create(
            SpecificationOptionRequest request) {

        SpecificationAttribute attribute = findActiveAttribute(
                request.attributeId()
        );

        if (attribute.getDataType() != SpecificationDataType.OPTION) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Options can only be created for OPTION data type"
            );
        }

        String value = request.value().trim();

        if (optionRepository.existsByAttribute_IdAndValueIgnoreCase(
                attribute.getId(), value)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This option already exists for the attribute"
            );
        }

        SpecificationOption option = new SpecificationOption();

        option.setAttribute(attribute);
        option.setValue(value);
        option.setSortOrder(request.sortOrder());

        return toResponse(optionRepository.save(option));
    }

    @Transactional(readOnly = true)
    public List<SpecificationOptionResponse> getByAttribute(
            Long attributeId) {

        findActiveAttribute(attributeId);

        return optionRepository
                .findAllByAttribute_IdOrderBySortOrderAsc(attributeId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public SpecificationOptionResponse update(
            Long id,
            SpecificationOptionRequest request) {

        SpecificationOption option = optionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Specification option not found"
                ));

        if (!option.getAttribute().getId().equals(request.attributeId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An option cannot be moved to another attribute"
            );
        }

        String value = request.value().trim();

        if (optionRepository.existsByAttribute_IdAndValueIgnoreCaseAndIdNot(
                request.attributeId(), value, id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This option already exists for the attribute"
            );
        }

        option.setValue(value);
        option.setSortOrder(request.sortOrder());

        return toResponse(optionRepository.save(option));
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
                    "Specification attribute is inactive"
            );
        }

        return attribute;
    }

    private SpecificationOptionResponse toResponse(
            SpecificationOption option) {

        return new SpecificationOptionResponse(
                option.getId(),
                option.getAttribute().getId(),
                option.getAttribute().getName(),
                option.getValue(),
                option.getSortOrder()
        );
    }
}

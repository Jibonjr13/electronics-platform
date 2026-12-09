
package com.electronics.backend.service;

import com.electronics.backend.dto.ShippingMethodRequest;
import com.electronics.backend.dto.ShippingMethodResponse;
import com.electronics.backend.entity.ShippingMethod;
import com.electronics.backend.repository.ShippingMethodRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ShippingMethodService {

    private final ShippingMethodRepository shippingMethodRepository;

    public ShippingMethodService(
            ShippingMethodRepository shippingMethodRepository
    ) {
        this.shippingMethodRepository = shippingMethodRepository;
    }

    @Transactional(readOnly = true)
    public List<ShippingMethodResponse> getActiveMethods() {
        return shippingMethodRepository
                .findAllByActiveTrueOrderByDeliveryChargeAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ShippingMethodResponse> getAllMethods() {
        return shippingMethodRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ShippingMethodResponse createMethod(
            ShippingMethodRequest request
    ) {
        validateRequest(request);

        ShippingMethod method = new ShippingMethod();
        applyRequest(method, request);

        if (request.defaultMethod()) {
            setDefaultMethod(method);
        }

        return toResponse(shippingMethodRepository.save(method));
    }

    @Transactional
    public ShippingMethodResponse updateMethod(
            Long id,
            ShippingMethodRequest request
    ) {
        validateRequest(request);

        ShippingMethod method = shippingMethodRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Shipping method not found"
                        )
                );

        boolean wasDefault = method.isDefaultMethod();

        applyRequest(method, request);

        if (request.defaultMethod()) {
            setDefaultMethod(method);
        } else if (wasDefault && request.active()) {
            throw new IllegalArgumentException(
                    "An active default shipping method must be maintained. "
                    + "Select another default method first."
            );
        } else if (wasDefault) {
            shippingMethodRepository.saveAndFlush(method);
            assignReplacementDefault(id);
        }

        return toResponse(shippingMethodRepository.save(method));
    }

    private void validateRequest(ShippingMethodRequest request) {
        if (request.estimatedMaxDays() < request.estimatedMinDays()) {
            throw new IllegalArgumentException(
                    "Maximum delivery days must be greater than or equal "
                    + "to minimum delivery days"
            );
        }

        if (request.defaultMethod() && !request.active()) {
            throw new IllegalArgumentException(
                    "An inactive shipping method cannot be the default"
            );
        }
    }

    private void applyRequest(
            ShippingMethod method,
            ShippingMethodRequest request
    ) {
        method.setName(request.name().trim());

        method.setDescription(
                request.description() == null
                        || request.description().isBlank()
                        ? null
                        : request.description().trim()
        );

        method.setDeliveryCharge(request.deliveryCharge());
        method.setEstimatedMinDays(request.estimatedMinDays());
        method.setEstimatedMaxDays(request.estimatedMaxDays());
        method.setActive(request.active());
        method.setDefaultMethod(request.defaultMethod());
    }

    private void setDefaultMethod(ShippingMethod target) {
        shippingMethodRepository
                .findByDefaultMethodTrueAndActiveTrue()
                .filter(current -> !current.getId().equals(target.getId()))
                .ifPresent(current -> {
                    current.setDefaultMethod(false);
                    shippingMethodRepository.saveAndFlush(current);
                });

        target.setDefaultMethod(true);
    }

    private void assignReplacementDefault(Long excludedId) {
        ShippingMethod replacement = shippingMethodRepository
                .findAllByActiveTrueOrderByDeliveryChargeAsc()
                .stream()
                .filter(method -> !method.getId().equals(excludedId))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Cannot deactivate the only active default "
                                + "shipping method. Create another active "
                                + "method first."
                        )
                );

        replacement.setDefaultMethod(true);
        shippingMethodRepository.save(replacement);
    }

    private ShippingMethodResponse toResponse(ShippingMethod method) {
        return new ShippingMethodResponse(
                method.getId(),
                method.getName(),
                method.getDescription(),
                method.getDeliveryCharge(),
                method.getEstimatedMinDays(),
                method.getEstimatedMaxDays(),
                method.isActive(),
                method.isDefaultMethod(),
                method.getCreatedAt(),
                method.getUpdatedAt()
        );
    }
}

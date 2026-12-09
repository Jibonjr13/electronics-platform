
package com.electronics.backend.service;

import com.electronics.backend.dto.CreateShipmentRequest;
import com.electronics.backend.dto.ShipmentResponse;
import com.electronics.backend.dto.ShipmentTrackingEventResponse;
import com.electronics.backend.dto.UpdateShipmentStatusRequest;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Shipment;
import com.electronics.backend.entity.ShipmentTrackingEvent;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.ShipmentStatus;

import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.ShipmentRepository;
import com.electronics.backend.repository.ShipmentTrackingEventRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;
    private final ShipmentTrackingEventRepository eventRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ShipmentService(
            ShipmentRepository shipmentRepository,
            ShipmentTrackingEventRepository eventRepository,
            OrderRepository orderRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.shipmentRepository = shipmentRepository;
        this.eventRepository = eventRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public ShipmentResponse createShipment(
            Long orderId,
            CreateShipmentRequest request,
            String adminEmail
    ) {
        User admin = getUser(adminEmail);

        // Lock order first to maintain consistent lock ordering.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found")
                );

        if (order.getStatus() != OrderStatus.CONFIRMED
                && order.getStatus() != OrderStatus.PROCESSING) {
            throw new IllegalArgumentException(
                    "Shipment can only be created for CONFIRMED "
                    + "or PROCESSING orders"
            );
        }

        if (shipmentRepository.findByOrderIdForUpdate(orderId).isPresent()) {
            throw new IllegalArgumentException(
                    "Shipment already exists for this order"
            );
        }

        String trackingNumber = request.trackingNumber().trim();

        if (shipmentRepository.findByTrackingNumber(trackingNumber).isPresent()) {
            throw new IllegalArgumentException(
                    "Tracking number is already in use"
            );
        }

        validateTrackingUrl(request.trackingUrl());

        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setCarrierName(request.carrierName().trim());
        shipment.setTrackingNumber(trackingNumber);
        shipment.setTrackingUrl(normalizeOptional(request.trackingUrl()));
        shipment.setStatus(ShipmentStatus.PENDING);
        shipment.setEstimatedDeliveryAt(request.estimatedDeliveryAt());
        shipment.setNotes(normalizeOptional(request.notes()));

        shipment = shipmentRepository.save(shipment);

        addTrackingEvent(
                shipment,
                ShipmentStatus.PENDING,
                "Shipment created",
                null,
                admin
        );

        return toResponse(shipment);
    }

    @Transactional
    public ShipmentResponse updateShipmentStatus(
            Long orderId,
            UpdateShipmentStatusRequest request,
            String adminEmail
    ) {
        User admin = getUser(adminEmail);

        // Always lock order before shipment.
        orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Order not found")
                );

        Shipment shipment = shipmentRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Shipment not found")
                );

        ShipmentStatus currentStatus = shipment.getStatus();
        ShipmentStatus newStatus = request.status();

        validateStatusTransition(currentStatus, newStatus);

        shipment.setStatus(newStatus);

        if (newStatus == ShipmentStatus.DELIVERED) {
            shipment.setDeliveredAt(LocalDateTime.now());
        }

        shipment = shipmentRepository.save(shipment);

        String description = request.description().trim();
        String location = normalizeOptional(request.location());

        addTrackingEvent(
                shipment,
                newStatus,
                description,
                location,
                admin
        );

        // Queue notification in the same transaction.
        notificationService.shipmentStatusChanged(
                shipment,
                description
        );

        return toResponse(shipment);
    }


    @Transactional(readOnly = true)
    public ShipmentResponse getAdminShipment(Long orderId) {

        orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        Shipment shipment = shipmentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Shipment not found"
                ));

        return toResponse(shipment);
    }


    @Transactional(readOnly = true)
    public ShipmentResponse getCustomerShipment(
            Long orderId,
            String customerEmail
    ) {
        User customer = getUser(customerEmail);

        Shipment shipment = shipmentRepository
                .findByOrderAndUser(orderId, customer.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Shipment not found")
                );

        return toResponse(shipment);
    }

    @Transactional(readOnly = true)
    public List<ShipmentTrackingEventResponse> getTrackingHistory(
            Long orderId,
            String customerEmail
    ) {
        User customer = getUser(customerEmail);

        Shipment shipment = shipmentRepository
                .findByOrderAndUser(orderId, customer.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Shipment not found")
                );

        return eventRepository
                .findAllByShipmentIdOrderByCreatedAtAsc(shipment.getId())
                .stream()
                .map(this::toEventResponse)
                .toList();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found")
                );
    }

    private void validateStatusTransition(
            ShipmentStatus current,
            ShipmentStatus next
    ) {
        boolean allowed = switch (current) {
            case PENDING ->
                    next == ShipmentStatus.PREPARING
                    || next == ShipmentStatus.CANCELLED;

            case PREPARING ->
                    next == ShipmentStatus.SHIPPED
                    || next == ShipmentStatus.FAILED
                    || next == ShipmentStatus.CANCELLED;

            case SHIPPED ->
                    next == ShipmentStatus.IN_TRANSIT
                    || next == ShipmentStatus.OUT_FOR_DELIVERY
                    || next == ShipmentStatus.FAILED
                    || next == ShipmentStatus.RETURNED;

            case IN_TRANSIT ->
                    next == ShipmentStatus.OUT_FOR_DELIVERY
                    || next == ShipmentStatus.FAILED
                    || next == ShipmentStatus.RETURNED;

            case OUT_FOR_DELIVERY ->
                    next == ShipmentStatus.DELIVERED
                    || next == ShipmentStatus.FAILED
                    || next == ShipmentStatus.RETURNED;

            case FAILED ->
                    next == ShipmentStatus.PREPARING
                    || next == ShipmentStatus.RETURNED;

            case DELIVERED, RETURNED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new IllegalArgumentException(
                    "Invalid shipment status transition: "
                    + current + " -> " + next
            );
        }
    }

    private void validateTrackingUrl(String trackingUrl) {
        if (trackingUrl == null || trackingUrl.isBlank()) {
            return;
        }

        try {
            URI uri = URI.create(trackingUrl.trim());

            if (!uri.isAbsolute()
                    || !"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null) {
                throw new IllegalArgumentException(
                        "Tracking URL must be a valid HTTPS URL"
                );
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Tracking URL must be a valid HTTPS URL"
            );
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private void addTrackingEvent(
            Shipment shipment,
            ShipmentStatus status,
            String description,
            String location,
            User admin
    ) {
        ShipmentTrackingEvent event = new ShipmentTrackingEvent();
        event.setShipment(shipment);
        event.setStatus(status);
        event.setDescription(description);
        event.setLocation(location);
        event.setCreatedBy(admin);

        eventRepository.save(event);
    }

    private ShipmentResponse toResponse(Shipment shipment) {
        List<ShipmentTrackingEventResponse> history =
                eventRepository
                        .findAllByShipmentIdOrderByCreatedAtAsc(
                                shipment.getId()
                        )
                        .stream()
                        .map(this::toEventResponse)
                        .toList();

        return new ShipmentResponse(
                shipment.getId(),
                shipment.getOrder().getId(),
                shipment.getOrder().getOrderNumber(),
                shipment.getCarrierName(),
                shipment.getTrackingNumber(),
                shipment.getTrackingUrl(),
                shipment.getStatus(),
                shipment.getEstimatedDeliveryAt(),
                shipment.getDeliveredAt(),
                shipment.getNotes(),
                shipment.getCreatedAt(),
                shipment.getUpdatedAt(),
                history
        );
    }

    private ShipmentTrackingEventResponse toEventResponse(
            ShipmentTrackingEvent event
    ) {
        return new ShipmentTrackingEventResponse(
                event.getId(),
                event.getStatus(),
                event.getDescription(),
                event.getLocation(),
                event.getCreatedBy() == null
                        ? null
                        : event.getCreatedBy().getName(),
                event.getCreatedAt()
        );
    }
}

package com.electronics.backend.service;

import com.electronics.backend.entity.*;
import com.electronics.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class FlashSaleReservationService {

    private final OrderItemRepository orderItems;
    private final FlashSaleItemRepository flashItems;

    public void release(Order order) {
        List<OrderItem> lines = orderItems.findAllByOrderId(order.getId());

        List<Long> ids = lines.stream()
                .map(OrderItem::getFlashSaleItem)
                .filter(Objects::nonNull)
                .map(FlashSaleItem::getId)
                .distinct()
                .sorted()
                .toList();

        Map<Long, FlashSaleItem> locked = new HashMap<>();

        for (Long id : ids) {
            flashItems.findByIdForUpdate(id)
                    .ifPresent(item -> locked.put(id, item));
        }

        for (OrderItem line : lines) {
            if (line.getFlashSaleItem() == null) {
                continue;
            }

            FlashSaleItem sale = locked.get(
                    line.getFlashSaleItem().getId()
            );

            if (sale != null) {
                sale.setReservedQuantity(
                        Math.max(
                                0,
                                sale.getReservedQuantity() - line.getQuantity()
                        )
                );
            }

            line.setFlashSaleItem(null);
        }
    }

    public void complete(Order order) {
        List<OrderItem> lines = orderItems.findAllByOrderId(order.getId());

        List<Long> ids = lines.stream()
                .map(OrderItem::getFlashSaleItem)
                .filter(Objects::nonNull)
                .map(FlashSaleItem::getId)
                .distinct()
                .sorted()
                .toList();

        Map<Long, FlashSaleItem> locked = new HashMap<>();

        for (Long id : ids) {
            flashItems.findByIdForUpdate(id)
                    .ifPresent(item -> locked.put(id, item));
        }

        for (OrderItem line : lines) {
            if (line.getFlashSaleItem() == null) {
                continue;
            }

            FlashSaleItem sale = locked.get(
                    line.getFlashSaleItem().getId()
            );

            if (sale != null) {
                sale.setReservedQuantity(
                        Math.max(
                                0,
                                sale.getReservedQuantity() - line.getQuantity()
                        )
                );

                sale.setSoldQuantity(
                        sale.getSoldQuantity() + line.getQuantity()
                );
            }
        }
    }
}
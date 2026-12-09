
package com.electronics.backend.dto;

import com.electronics.backend.enums.RefundInvestigationStatus;

import java.time.LocalDateTime;

public record RefundInvestigationResponse(

    Long id,
    Long paymentTransactionId,
    String refundTranId,
    String orderNumber,
    String reason,
    RefundInvestigationStatus status,
    String openedByEmail,
    String assignedToEmail,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    LocalDateTime closedAt

) {}

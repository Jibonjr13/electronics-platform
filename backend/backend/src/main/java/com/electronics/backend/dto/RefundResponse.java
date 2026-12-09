
package com.electronics.backend.dto;

import com.electronics.backend.enums.PaymentTransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundResponse(

    Long transactionId,

    String orderNumber,

    String refundTranId,

    String refundRefId,

    BigDecimal amount,

    String currency,

    PaymentTransactionStatus status,

    LocalDateTime createdAt

) {}

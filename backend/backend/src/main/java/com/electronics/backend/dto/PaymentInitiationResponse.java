
package com.electronics.backend.dto;

import java.math.BigDecimal;

public record PaymentInitiationResponse(
    Long orderId,
    String orderNumber,
    String tranId,
    String gatewayPageUrl,
    BigDecimal amount,
    String currency,
    String transactionStatus
) {}


package com.electronics.backend.dto;

import java.time.LocalDateTime;

public record RefundInvestigationEventResponse(

    Long id,
    String eventType,
    String note,
    String actorEmail,
    LocalDateTime createdAt

) {}

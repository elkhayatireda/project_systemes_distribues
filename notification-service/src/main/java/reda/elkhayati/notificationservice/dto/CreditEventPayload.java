package reda.elkhayati.notificationservice.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditEventPayload(
        String eventId,
        String eventType,
        String reference,
        String customerId,
        String channel,
        Instant timestamp,
        BigDecimal amount,
        Integer durationMonths,
        String status,
        String decisionReason,
        String advisorId
) {}

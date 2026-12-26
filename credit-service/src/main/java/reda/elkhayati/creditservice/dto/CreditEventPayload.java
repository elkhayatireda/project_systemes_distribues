package reda.elkhayati.creditservice.dto;

import reda.elkhayati.creditservice.domain.CreditRequestStatus;
import reda.elkhayati.creditservice.domain.SubmissionChannel;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditEventPayload(
        String eventId,
        String eventType,
        String reference,
        String customerId,
        SubmissionChannel channel,
        Instant timestamp,
        BigDecimal amount,
        Integer durationMonths,
        CreditRequestStatus status,
        String decisionReason,
        String advisorId
) {}

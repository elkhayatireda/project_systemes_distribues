package reda.elkhayati.creditservice.dto;

import reda.elkhayati.creditservice.domain.CreditRequestStatus;
import reda.elkhayati.creditservice.domain.SubmissionChannel;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditRequestResponseDto(
        Long id,
        String reference,
        String customerId,
        String customerName,
        BigDecimal amount,
        Integer durationMonths,
        CreditRequestStatus status,
        SubmissionChannel channel,
        Instant submittedAt,
        Instant decidedAt,
        String decisionReason,
        String advisorId
) {}

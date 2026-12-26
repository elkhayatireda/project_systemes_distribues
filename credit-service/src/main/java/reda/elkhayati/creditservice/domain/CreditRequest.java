package reda.elkhayati.creditservice.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "credit_requests", indexes = {
        @Index(name = "idx_credit_reference", columnList = "reference", unique = true),
        @Index(name = "idx_credit_customer_id", columnList = "customerId"),
        @Index(name = "idx_credit_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String reference;

    @Column(nullable = false, length = 128)
    private String customerId;

    @Column(length = 128)
    private String customerName;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private Integer durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CreditRequestStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SubmissionChannel channel;

    @Column(nullable = false, updatable = false)
    private Instant submittedAt;

    private Instant decidedAt;

    @Column(length = 500)
    private String decisionReason;

    @Column(length = 128)
    private String advisorId;

    @Version
    private Long version;
}

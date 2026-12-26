package reda.elkhayati.notificationservice.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "notifications", indexes = {
        @Index(name = "idx_notif_event_id", columnList = "eventId", unique = true),
        @Index(name = "idx_notif_customer_id", columnList = "customerId")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(nullable = false, length = 128)
    private String customerId;

    @Column(nullable = false, length = 32)
    private String creditReference;

    @Column(nullable = false, length = 16)
    private String decision;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false)
    private Instant eventTimestamp;

    @Column(nullable = false)
    private Instant createdAt;
}

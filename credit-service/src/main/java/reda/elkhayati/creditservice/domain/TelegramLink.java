package reda.elkhayati.creditservice.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "telegram_links", indexes = {
        @Index(name = "idx_tg_link_customer", columnList = "customerId", unique = true),
        @Index(name = "idx_tg_link_telegram_id", columnList = "telegramUserId", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TelegramLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 128)
    private String customerId;

    @Column(length = 128)
    private String customerName;

    @Column(nullable = false, unique = true)
    private Long telegramUserId;

    @Column(nullable = false)
    private Instant linkedAt;
}

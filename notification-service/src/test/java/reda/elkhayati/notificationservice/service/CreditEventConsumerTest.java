package reda.elkhayati.notificationservice.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reda.elkhayati.notificationservice.dto.CreditEventPayload;
import reda.elkhayati.notificationservice.repository.NotificationRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class CreditEventConsumerTest {

    @Autowired
    private CreditEventConsumer consumer;

    @Autowired
    private NotificationRepository notificationRepository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldConsumeDecisionEventIdempotently() {
        String eventId = UUID.randomUUID().toString();
        CreditEventPayload event = new CreditEventPayload(
                eventId,
                "CREDIT_REQUEST_DECIDED",
                "CR-TEST01",
                "client-a",
                "ANGULAR",
                Instant.now(),
                new BigDecimal("20000"),
                24,
                "ACCEPTED",
                "Approuvé",
                "advisor-1"
        );

        consumer.processDecisionEvent(event);
        consumer.processDecisionEvent(event); // Replay same event

        long count = notificationRepository.findByCustomerIdOrderByCreatedAtDesc("client-a")
                .stream()
                .filter(n -> eventId.equals(n.getEventId()))
                .count();
        assertEquals(1, count);
    }
}

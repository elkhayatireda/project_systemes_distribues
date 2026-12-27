package reda.elkhayati.notificationservice.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reda.elkhayati.notificationservice.domain.Notification;
import reda.elkhayati.notificationservice.repository.NotificationRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Fait passer les événements par un vrai broker Kafka embarqué. */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = "credit-events", bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class CreditEventKafkaTest {

    @Autowired
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Autowired
    private NotificationRepository notificationRepository;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldCreateSingleNotificationWhenEventIsReplayed() throws Exception {
        String replayed = event("evt-1", "CR-KAFKA1");
        kafkaTemplate.send("credit-events", "CR-KAFKA1", replayed).get();
        kafkaTemplate.send("credit-events", "CR-KAFKA1", replayed).get();
        // Dernier événement : quand il est traité, les deux précédents l'ont été aussi.
        kafkaTemplate.send("credit-events", "CR-KAFKA2", event("evt-2", "CR-KAFKA2")).get();

        List<Notification> notifications = List.of();
        Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (Instant.now().isBefore(deadline)
                && notifications.stream().noneMatch(n -> n.getEventId().equals("evt-2"))) {
            Thread.sleep(200);
            notifications = notificationRepository.findByCustomerIdOrderByCreatedAtDesc("client-kafka");
        }

        assertEquals(1, notifications.stream().filter(n -> n.getEventId().equals("evt-1")).count());
        assertEquals(1, notifications.stream().filter(n -> n.getEventId().equals("evt-2")).count());
    }

    private String event(String eventId, String reference) {
        return """
                {"eventId":"%s","eventType":"CREDIT_REQUEST_DECIDED","reference":"%s","customerId":"client-kafka",
                 "channel":"TELEGRAM","timestamp":"2026-01-01T10:00:00Z","amount":20000,"durationMonths":24,
                 "status":"ACCEPTED","decisionReason":"Dossier complet","advisorId":"conseiller"}
                """.formatted(eventId, reference);
    }
}

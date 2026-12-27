package reda.elkhayati.notificationservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import reda.elkhayati.notificationservice.dto.CreditEventPayload;

@Service
@RequiredArgsConstructor
@Slf4j
public class CreditEventConsumer {

    private final NotificationPersistenceService persistenceService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "credit-events", groupId = "notification-service-group")
    public void consume(String message, Acknowledgment acknowledgment) {
        try {
            CreditEventPayload event = objectMapper.readValue(message, CreditEventPayload.class);
            if ("CREDIT_REQUEST_DECIDED".equals(event.eventType())) {
                persistenceService.processDecisionEvent(event);
            }
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("Error processing Kafka credit event, offset will not be committed: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to process credit event", e);
        }
    }

    public void processDecisionEvent(CreditEventPayload event) {
        persistenceService.processDecisionEvent(event);
    }
}

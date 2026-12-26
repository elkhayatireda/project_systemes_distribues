package reda.elkhayati.notificationservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reda.elkhayati.notificationservice.domain.Notification;
import reda.elkhayati.notificationservice.dto.CreditEventPayload;
import reda.elkhayati.notificationservice.repository.NotificationRepository;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class CreditEventConsumer {

    private final NotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "credit-events", groupId = "notification-service-group")
    public void consume(String message, Acknowledgment acknowledgment) {
        try {
            CreditEventPayload event = objectMapper.readValue(message, CreditEventPayload.class);
            if ("CREDIT_REQUEST_DECIDED".equals(event.eventType())) {
                processDecisionEvent(event);
            }
            acknowledgment.acknowledge();
        } catch (Exception e) {
            log.error("Error processing Kafka credit event, offset will not be committed: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to process credit event", e);
        }
    }

    @Transactional
    public void processDecisionEvent(CreditEventPayload event) {
        if (notificationRepository.existsByEventId(event.eventId())) {
            log.info("Duplicate event {} ignored (idempotent)", event.eventId());
            return;
        }
        try {
            Notification notification = Notification.builder()
                    .eventId(event.eventId())
                    .customerId(event.customerId())
                    .creditReference(event.reference())
                    .decision(event.status())
                    .reason(event.decisionReason() != null ? event.decisionReason() : "")
                    .eventTimestamp(event.timestamp() != null ? event.timestamp() : Instant.now())
                    .createdAt(Instant.now())
                    .build();
            notificationRepository.save(notification);
            log.info("Created notification for customer {} on credit {}", event.customerId(), event.reference());
        } catch (DataIntegrityViolationException e) {
            log.info("Concurrent duplicate event {} ignored (DB constraint)", event.eventId());
        }
    }
}

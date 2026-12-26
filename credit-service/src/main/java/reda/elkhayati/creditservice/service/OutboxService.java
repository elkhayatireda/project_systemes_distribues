package reda.elkhayati.creditservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reda.elkhayati.creditservice.domain.OutboxEvent;
import reda.elkhayati.creditservice.dto.CreditEventPayload;
import reda.elkhayati.creditservice.repository.OutboxEventRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxService {

    public static final String TOPIC_CREDIT_EVENTS = "credit-events";

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void enqueueEvent(CreditEventPayload payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            OutboxEvent event = OutboxEvent.builder()
                    .eventId(payload.eventId() != null ? payload.eventId() : UUID.randomUUID().toString())
                    .eventType(payload.eventType())
                    .aggregateKey(payload.reference())
                    .topic(TOPIC_CREDIT_EVENTS)
                    .payload(json)
                    .createdAt(Instant.now())
                    .published(false)
                    .build();
            outboxEventRepository.save(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize credit event", e);
        }
    }

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByPublishedFalseOrderByCreatedAtAsc();
        for (OutboxEvent event : pending) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getAggregateKey(), event.getPayload()).get();
                event.setPublished(true);
                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
                log.debug("Published outbox event {} ({}) for key {}", event.getEventId(), event.getEventType(), event.getAggregateKey());
            } catch (Exception e) {
                log.warn("Failed to publish outbox event {} to Kafka, will retry: {}", event.getEventId(), e.getMessage());
                break; // preserve ordering
            }
        }
    }
}

package reda.elkhayati.notificationservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reda.elkhayati.notificationservice.domain.Notification;
import reda.elkhayati.notificationservice.dto.CreditEventPayload;
import reda.elkhayati.notificationservice.repository.NotificationRepository;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationPersistenceService {

    private final NotificationRepository notificationRepository;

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
            notificationRepository.saveAndFlush(notification);
            log.info("Created notification for customer {} on credit {}", event.customerId(), event.reference());
        } catch (DataIntegrityViolationException e) {
            if (notificationRepository.existsByEventId(event.eventId())) {
                log.info("Concurrent duplicate event {} ignored (DB constraint)", event.eventId());
            } else {
                throw e;
            }
        }
    }
}

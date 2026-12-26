package reda.elkhayati.notificationservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import reda.elkhayati.notificationservice.domain.Notification;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByEventId(String eventId);
    List<Notification> findByCustomerIdOrderByCreatedAtDesc(String customerId);
}

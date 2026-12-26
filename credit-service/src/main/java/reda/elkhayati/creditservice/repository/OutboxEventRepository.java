package reda.elkhayati.creditservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import reda.elkhayati.creditservice.domain.OutboxEvent;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {
    List<OutboxEvent> findTop50ByPublishedFalseOrderByCreatedAtAsc();
}

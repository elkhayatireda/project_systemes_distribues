package reda.elkhayati.creditservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import reda.elkhayati.creditservice.domain.TelegramLink;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {
    Optional<TelegramLink> findByCustomerId(String customerId);
    Optional<TelegramLink> findByTelegramUserId(Long telegramUserId);
    void deleteByCustomerId(String customerId);
}

package reda.elkhayati.creditservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import reda.elkhayati.creditservice.domain.TelegramLinkToken;

import java.util.Optional;

public interface TelegramLinkTokenRepository extends JpaRepository<TelegramLinkToken, Long> {
    Optional<TelegramLinkToken> findByToken(String token);
}

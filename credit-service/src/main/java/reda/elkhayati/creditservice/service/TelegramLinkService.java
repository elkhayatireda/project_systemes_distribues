package reda.elkhayati.creditservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reda.elkhayati.creditservice.domain.TelegramLink;
import reda.elkhayati.creditservice.domain.TelegramLinkToken;
import reda.elkhayati.creditservice.dto.TelegramLinkDtos;
import reda.elkhayati.creditservice.exception.BusinessRuleException;
import reda.elkhayati.creditservice.repository.TelegramLinkRepository;
import reda.elkhayati.creditservice.repository.TelegramLinkTokenRepository;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TelegramLinkService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long TOKEN_TTL_MINUTES = 10;

    private final TelegramLinkRepository linkRepository;
    private final TelegramLinkTokenRepository tokenRepository;

    @Transactional
    public TelegramLinkDtos.TokenResponse generateLinkToken(String customerId, String customerName) {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = Instant.now();
        Instant expiresAt = now.plus(TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);

        TelegramLinkToken entity = TelegramLinkToken.builder()
                .token(token)
                .customerId(customerId)
                .customerName(customerName)
                .createdAt(now)
                .expiresAt(expiresAt)
                .used(false)
                .build();

        tokenRepository.save(entity);
        return new TelegramLinkDtos.TokenResponse(token, expiresAt);
    }

    @Transactional
    public TelegramLink verifyAndLink(String tokenValue, Long telegramUserId) {
        TelegramLinkToken token = tokenRepository.findByToken(tokenValue)
                .orElseThrow(() -> new BusinessRuleException("Jeton de liaison invalide."));

        if (token.isUsed()) {
            throw new BusinessRuleException("Ce jeton de liaison a déjà été utilisé.");
        }
        if (Instant.now().isAfter(token.getExpiresAt())) {
            throw new BusinessRuleException("Ce jeton de liaison a expiré.");
        }

        // Prevent conflicting associations
        Optional<TelegramLink> existingByTelegram = linkRepository.findByTelegramUserId(telegramUserId);
        if (existingByTelegram.isPresent() && !existingByTelegram.get().getCustomerId().equals(token.getCustomerId())) {
            throw new BusinessRuleException("Ce compte Telegram est déjà associé à un autre client E-Bank.");
        }

        Optional<TelegramLink> existingByCustomer = linkRepository.findByCustomerId(token.getCustomerId());
        if (existingByCustomer.isPresent() && !existingByCustomer.get().getTelegramUserId().equals(telegramUserId)) {
            throw new BusinessRuleException("Votre compte E-Bank est déjà associé à un autre compte Telegram. Veuillez d'abord révoquer l'association.");
        }

        token.setUsed(true);
        tokenRepository.save(token);

        if (existingByCustomer.isPresent()) {
            return existingByCustomer.get();
        }

        TelegramLink link = TelegramLink.builder()
                .customerId(token.getCustomerId())
                .customerName(token.getCustomerName())
                .telegramUserId(telegramUserId)
                .linkedAt(Instant.now())
                .build();
        return linkRepository.save(link);
    }

    @Transactional(readOnly = true)
    public TelegramLinkDtos.LinkStatusResponse getLinkStatus(String customerId) {
        return linkRepository.findByCustomerId(customerId)
                .map(link -> new TelegramLinkDtos.LinkStatusResponse(true, link.getTelegramUserId(), link.getLinkedAt()))
                .orElse(new TelegramLinkDtos.LinkStatusResponse(false, null, null));
    }

    @Transactional
    public void revokeLink(String customerId) {
        linkRepository.deleteByCustomerId(customerId);
        tokenRepository.findByCustomerIdAndUsedFalse(customerId).forEach(t -> {
            t.setUsed(true);
            tokenRepository.save(t);
        });
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> findByTelegramUserId(Long telegramUserId) {
        return linkRepository.findByTelegramUserId(telegramUserId);
    }
}

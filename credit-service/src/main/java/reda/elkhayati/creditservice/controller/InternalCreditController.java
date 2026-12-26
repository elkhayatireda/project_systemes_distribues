package reda.elkhayati.creditservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.domain.TelegramLink;
import reda.elkhayati.creditservice.dto.CreateCreditRequestDto;
import reda.elkhayati.creditservice.dto.CreditRequestResponseDto;
import reda.elkhayati.creditservice.dto.TelegramLinkDtos;
import reda.elkhayati.creditservice.exception.BusinessRuleException;
import reda.elkhayati.creditservice.service.CreditRequestService;
import reda.elkhayati.creditservice.service.TelegramLinkService;

import java.util.List;

@RestController
@RequestMapping("/api/internal/telegram")
@RequiredArgsConstructor
public class InternalCreditController {

    private final TelegramLinkService telegramLinkService;
    private final CreditRequestService creditRequestService;

    @Value("${ebank.internal.secret}")
    private String internalSecret;

    @PostMapping("/verify-link")
    public ResponseEntity<TelegramLinkDtos.LinkStatusResponse> verifyLink(
            @RequestHeader("X-Internal-Secret") String secret,
            @Valid @RequestBody TelegramLinkDtos.VerifyTokenRequest request) {
        validateSecret(secret);
        TelegramLink link = telegramLinkService.verifyAndLink(request.token(), request.telegramUserId());
        return ResponseEntity.ok(new TelegramLinkDtos.LinkStatusResponse(true, link.getTelegramUserId(), link.getLinkedAt()));
    }

    @PostMapping("/credits")
    public ResponseEntity<CreditRequestResponseDto> submitFromTelegram(
            @RequestHeader("X-Internal-Secret") String secret,
            @RequestHeader("X-Telegram-User-Id") Long telegramUserId,
            @Valid @RequestBody CreateCreditRequestDto dto) {
        validateSecret(secret);
        TelegramLink link = requireLinkedUser(telegramUserId);
        CreditRequestResponseDto created = creditRequestService.submitRequest(
                dto, link.getCustomerId(), link.getCustomerName(), SubmissionChannel.TELEGRAM);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/credits")
    public ResponseEntity<List<CreditRequestResponseDto>> getMyRequestsFromTelegram(
            @RequestHeader("X-Internal-Secret") String secret,
            @RequestHeader("X-Telegram-User-Id") Long telegramUserId) {
        validateSecret(secret);
        TelegramLink link = requireLinkedUser(telegramUserId);
        return ResponseEntity.ok(creditRequestService.getCustomerRequests(link.getCustomerId()));
    }

    @GetMapping("/credits/{reference}")
    public ResponseEntity<CreditRequestResponseDto> getByReferenceFromTelegram(
            @RequestHeader("X-Internal-Secret") String secret,
            @RequestHeader("X-Telegram-User-Id") Long telegramUserId,
            @PathVariable String reference) {
        validateSecret(secret);
        TelegramLink link = requireLinkedUser(telegramUserId);
        return ResponseEntity.ok(creditRequestService.getByReferenceForCustomer(reference, link.getCustomerId()));
    }

    private TelegramLink requireLinkedUser(Long telegramUserId) {
        return telegramLinkService.findByTelegramUserId(telegramUserId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Votre compte Telegram n'est pas associé à un compte E-Bank. Veuillez effectuer la liaison depuis l'application web."));
    }

    private void validateSecret(String secret) {
        if (internalSecret == null || !internalSecret.equals(secret)) {
            throw new AccessDeniedException("Invalid internal service secret");
        }
    }
}

package reda.elkhayati.creditservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reda.elkhayati.creditservice.dto.TelegramLinkDtos;
import reda.elkhayati.creditservice.service.TelegramLinkService;

@RestController
@RequestMapping("/api/telegram-link")
@RequiredArgsConstructor
@Tag(name = "Telegram Linking", description = "Secure Telegram account linking for authenticated customers")
public class TelegramLinkController {

    private final TelegramLinkService telegramLinkService;

    @PostMapping("/token")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Generate a short-lived single-use Telegram linking token")
    public ResponseEntity<TelegramLinkDtos.TokenResponse> generateToken(@AuthenticationPrincipal Jwt jwt) {
        String customerName = jwt.getClaimAsString("name");
        if (customerName == null || customerName.isBlank()) {
            customerName = jwt.getClaimAsString("preferred_username");
        }
        return ResponseEntity.ok(telegramLinkService.generateLinkToken(jwt.getSubject(), customerName));
    }

    @GetMapping("/status")
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Get current Telegram link status")
    public ResponseEntity<TelegramLinkDtos.LinkStatusResponse> getStatus(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(telegramLinkService.getLinkStatus(jwt.getSubject()));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "Revoke Telegram account link")
    public ResponseEntity<Void> revokeLink(@AuthenticationPrincipal Jwt jwt) {
        telegramLinkService.revokeLink(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}

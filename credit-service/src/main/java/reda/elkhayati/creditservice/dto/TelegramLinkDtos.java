package reda.elkhayati.creditservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public class TelegramLinkDtos {

    public record TokenResponse(
            String token,
            Instant expiresAt
    ) {}

    public record LinkStatusResponse(
            boolean linked,
            Long telegramUserId,
            Instant linkedAt
    ) {}

    public record VerifyTokenRequest(
            @NotBlank(message = "Le jeton est obligatoire")
            String token,
            @NotNull(message = "L'identifiant Telegram est obligatoire")
            Long telegramUserId
    ) {}
}

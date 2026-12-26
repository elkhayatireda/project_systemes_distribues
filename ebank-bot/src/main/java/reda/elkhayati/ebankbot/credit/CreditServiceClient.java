package halima.idouaksim.ebankbot.credit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class CreditServiceClient {

    private final RestClient restClient;
    private final String internalSecret;

    public CreditServiceClient(
            @Value("${credit.service.url:http://localhost:8059}") String creditServiceUrl,
            @Value("${ebank.internal.secret:ebank-internal-secret-change-in-prod}") String internalSecret) {
        this.restClient = RestClient.builder().baseUrl(creditServiceUrl).build();
        this.internalSecret = internalSecret;
    }

    public Map<String, Object> verifyTelegramLink(String token, Long telegramUserId) {
        return restClient.post()
                .uri("/api/internal/telegram/verify-link")
                .header("X-Internal-Secret", internalSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("token", token, "telegramUserId", telegramUserId))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public Map<String, Object> submitCreditRequest(Long telegramUserId, BigDecimal amount, int durationMonths) {
        return restClient.post()
                .uri("/api/internal/telegram/credits")
                .header("X-Internal-Secret", internalSecret)
                .header("X-Telegram-User-Id", String.valueOf(telegramUserId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", amount, "durationMonths", durationMonths))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public List<Map<String, Object>> getMyCreditRequests(Long telegramUserId) {
        return restClient.get()
                .uri("/api/internal/telegram/credits")
                .header("X-Internal-Secret", internalSecret)
                .header("X-Telegram-User-Id", String.valueOf(telegramUserId))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public Map<String, Object> getCreditRequestStatus(Long telegramUserId, String reference) {
        return restClient.get()
                .uri("/api/internal/telegram/credits/{reference}", reference)
                .header("X-Internal-Secret", internalSecret)
                .header("X-Telegram-User-Id", String.valueOf(telegramUserId))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}

package halima.idouaksim.ebankbot.credit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

/** Association du compte Telegram. Les demandes de crédit passent par MCP : voir CreditMcpTools. */
@Service
public class CreditServiceClient {

    private final RestClient restClient;
    private final String internalSecret;

    public CreditServiceClient(
            @Value("${credit.service.url:http://localhost:8059}") String creditServiceUrl,
            @Value("${ebank.internal.secret}") String internalSecret) {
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
}

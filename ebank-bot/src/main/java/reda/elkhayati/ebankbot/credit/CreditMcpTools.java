package halima.idouaksim.ebankbot.credit;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Appelle, via le protocole MCP, les outils exposés par credit-service. */
@Service
public class CreditMcpTools {

    private final McpSyncClient creditClient;
    private final JsonMapper jsonMapper = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    public CreditMcpTools(List<McpSyncClient> mcpClients) {
        this.creditClient = mcpClients.stream()
                .filter(client -> CreditMcpConfig.CREDIT_CONNECTION.equals(client.getClientInfo().title()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Connexion MCP 'credit' non configurée."));
    }

    public Map<String, Object> submitCreditRequest(Long telegramUserId, BigDecimal amount, int durationMonths) {
        return jsonMapper.readValue(
                call("submitCreditRequest", Map.of(
                        "telegramUserId", telegramUserId,
                        "amount", amount,
                        "durationMonths", durationMonths)),
                new TypeReference<>() {});
    }

    public List<Map<String, Object>> getMyCreditRequests(Long telegramUserId) {
        return jsonMapper.readValue(
                call("getMyCreditRequests", Map.of("telegramUserId", telegramUserId)),
                new TypeReference<>() {});
    }

    public Map<String, Object> getCreditRequestStatus(Long telegramUserId, String reference) {
        return jsonMapper.readValue(
                call("getCreditRequestStatus", Map.of(
                        "telegramUserId", telegramUserId,
                        "reference", reference)),
                new TypeReference<>() {});
    }

    private String call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = creditClient.callTool(
                McpSchema.CallToolRequest.builder(tool).arguments(arguments).build());
        String text = result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(content -> ((McpSchema.TextContent) content).text())
                .collect(Collectors.joining("\n"));
        if (Boolean.TRUE.equals(result.isError())) {
            // Spring AI place le message de la cause d'origine sur la dernière ligne.
            String[] lines = text.strip().split("\\R");
            throw new CreditToolException(lines[lines.length - 1]);
        }
        return text;
    }
}

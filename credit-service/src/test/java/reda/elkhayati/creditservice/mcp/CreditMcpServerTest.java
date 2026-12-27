package reda.elkhayati.creditservice.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.service.CreditRequestService;
import reda.elkhayati.creditservice.service.TelegramLinkService;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Appelle le serveur MCP par HTTP, comme le fait le chatbot. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CreditMcpServerTest {

    private static final long TELEGRAM_USER = 555001L;

    @Value("${local.server.port}")
    private int port;

    @Value("${ebank.internal.secret}")
    private String secret;

    @Autowired
    private CreditRequestService creditRequestService;

    @Autowired
    private TelegramLinkService telegramLinkService;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldRejectCallerWithoutInternalSecret() {
        try (McpSyncClient client = client("mauvais-secret")) {
            assertThrows(RuntimeException.class, client::initialize);
        }
    }

    @Test
    void shouldExposeCreditToolsAndSubmitForLinkedCustomerOnly() {
        try (McpSyncClient client = client(secret)) {
            client.initialize();

            Set<String> tools = client.listTools().tools().stream()
                    .map(McpSchema.Tool::name).collect(Collectors.toSet());
            assertEquals(Set.of("submitCreditRequest", "getMyCreditRequests", "getCreditRequestStatus"), tools);

            // Compte Telegram non associé
            assertTrue(submit(client, 20000).isError());

            String token = telegramLinkService.generateLinkToken("client-mcp", "Amina").token();
            telegramLinkService.verifyAndLink(token, TELEGRAM_USER);

            // Montant hors limites : même règle que pour Angular
            assertTrue(submit(client, 10).isError());
            assertTrue(creditRequestService.getCustomerRequests("client-mcp").isEmpty());

            assertFalse(submit(client, 20000).isError());
            var requests = creditRequestService.getCustomerRequests("client-mcp");
            assertEquals(1, requests.size());
            assertEquals(SubmissionChannel.TELEGRAM, requests.getFirst().channel());
        }
    }

    private McpSchema.CallToolResult submit(McpSyncClient client, int amount) {
        return client.callTool(McpSchema.CallToolRequest.builder("submitCreditRequest")
                .arguments(Map.of("telegramUserId", TELEGRAM_USER, "amount", amount, "durationMonths", 24))
                .build());
    }

    private McpSyncClient client(String internalSecret) {
        return McpClient.sync(HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .httpRequestCustomizer((request, method, uri, body, context) ->
                        request.setHeader("X-Internal-Secret", internalSecret))
                .build()).build();
    }
}

package halima.idouaksim.ebankbot.credit;

import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CreditMcpConfig {

    /** Nom de la connexion dans spring.ai.mcp.client.streamable-http.connections. */
    static final String CREDIT_CONNECTION = "credit";

    /** Ajoute le secret inter-services, uniquement vers le serveur MCP de credit-service. */
    @Bean
    McpClientCustomizer<HttpClientStreamableHttpTransport.Builder> creditMcpAuthentication(
            @Value("${ebank.internal.secret}") String internalSecret) {
        return (connectionName, transport) -> {
            if (CREDIT_CONNECTION.equals(connectionName)) {
                transport.httpRequestCustomizer((request, method, uri, body, context) ->
                        request.setHeader("X-Internal-Secret", internalSecret));
            }
        };
    }

    /**
     * Les outils de crédit ne sont pas proposés au LLM : il pourrait sinon choisir l'identifiant
     * Telegram ou déposer sans confirmation. Seule la machine à états les appelle.
     */
    @Bean
    McpToolFilter excludeCreditToolsFromLlm() {
        return (connection, tool) -> !CREDIT_CONNECTION.equals(connection.clientInfo().title());
    }
}

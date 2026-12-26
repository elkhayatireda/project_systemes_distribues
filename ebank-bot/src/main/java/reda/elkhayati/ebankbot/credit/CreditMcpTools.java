package halima.idouaksim.ebankbot.credit;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class CreditMcpTools {

    private static final ThreadLocal<Long> CURRENT_TELEGRAM_USER = new ThreadLocal<>();

    private final CreditServiceClient creditServiceClient;

    public CreditMcpTools(CreditServiceClient creditServiceClient) {
        this.creditServiceClient = creditServiceClient;
    }

    public static void setCurrentTelegramUser(Long telegramUserId) {
        CURRENT_TELEGRAM_USER.set(telegramUserId);
    }

    public static void clearCurrentTelegramUser() {
        CURRENT_TELEGRAM_USER.remove();
    }

    @Tool(description = "Soumettre une demande de crédit pour le client authentifié via Telegram après confirmation explicite.")
    public Map<String, Object> submitCreditRequest(
            @ToolParam(description = "Montant du crédit en MAD (entre 1000 et 10000000)") BigDecimal amount,
            @ToolParam(description = "Durée du crédit en mois (entre 3 et 360)") int durationMonths) {
        Long userId = requireUser();
        return creditServiceClient.submitCreditRequest(userId, amount, durationMonths);
    }

    @Tool(description = "Récupérer la liste des demandes de crédit du client authentifié.")
    public List<Map<String, Object>> getMyCreditRequests() {
        Long userId = requireUser();
        return creditServiceClient.getMyCreditRequests(userId);
    }

    @Tool(description = "Récupérer le statut d'une demande de crédit spécifique par sa référence.")
    public Map<String, Object> getCreditRequestStatus(
            @ToolParam(description = "Référence de la demande de crédit (ex: CR-XXXXXX)") String reference) {
        Long userId = requireUser();
        return creditServiceClient.getCreditRequestStatus(userId, reference);
    }

    private Long requireUser() {
        Long userId = CURRENT_TELEGRAM_USER.get();
        if (userId == null) {
            throw new IllegalStateException("Utilisateur Telegram non authentifié.");
        }
        return userId;
    }
}

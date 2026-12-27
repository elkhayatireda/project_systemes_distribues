package reda.elkhayati.creditservice.mcp;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.domain.TelegramLink;
import reda.elkhayati.creditservice.dto.CreateCreditRequestDto;
import reda.elkhayati.creditservice.dto.CreditRequestResponseDto;
import reda.elkhayati.creditservice.exception.BusinessRuleException;
import reda.elkhayati.creditservice.service.CreditRequestService;
import reda.elkhayati.creditservice.service.TelegramLinkService;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CreditMcpServerTools {

    private final CreditRequestService creditRequestService;
    private final TelegramLinkService telegramLinkService;

    @Tool(description = "Soumettre une demande de crédit pour un client Telegram vérifié.")
    public CreditRequestResponseDto submitCreditRequest(
            @ToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId,
            @ToolParam(description = "Montant du crédit en MAD") BigDecimal amount,
            @ToolParam(description = "Durée du crédit en mois") Integer durationMonths) {
        TelegramLink link = requireLinkedUser(telegramUserId);
        return creditRequestService.submitRequest(
                new CreateCreditRequestDto(amount, durationMonths),
                link.getCustomerId(),
                link.getCustomerName(),
                SubmissionChannel.TELEGRAM);
    }

    @Tool(description = "Récupérer les demandes de crédit d'un client Telegram vérifié.")
    public List<CreditRequestResponseDto> getMyCreditRequests(
            @ToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId) {
        TelegramLink link = requireLinkedUser(telegramUserId);
        return creditRequestService.getCustomerRequests(link.getCustomerId());
    }

    @Tool(description = "Récupérer le statut d'une demande de crédit par référence pour un client Telegram vérifié.")
    public CreditRequestResponseDto getCreditRequestStatus(
            @ToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId,
            @ToolParam(description = "Référence de la demande") String reference) {
        TelegramLink link = requireLinkedUser(telegramUserId);
        return creditRequestService.getByReferenceForCustomer(reference, link.getCustomerId());
    }

    private TelegramLink requireLinkedUser(Long telegramUserId) {
        return telegramLinkService.findByTelegramUserId(telegramUserId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Votre compte Telegram n'est pas associé à un compte E-Bank."));
    }
}

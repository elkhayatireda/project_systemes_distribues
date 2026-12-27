package reda.elkhayati.creditservice.mcp;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import reda.elkhayati.creditservice.domain.SubmissionChannel;
import reda.elkhayati.creditservice.domain.TelegramLink;
import reda.elkhayati.creditservice.dto.CreateCreditRequestDto;
import reda.elkhayati.creditservice.dto.CreditRequestResponseDto;
import reda.elkhayati.creditservice.exception.BusinessRuleException;
import reda.elkhayati.creditservice.exception.ResourceNotFoundException;
import reda.elkhayati.creditservice.service.CreditRequestService;
import reda.elkhayati.creditservice.service.TelegramLinkService;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Outils MCP exposés sur /mcp. L'accès est réservé au chatbot (voir SecurityConfig) ;
 * le client est toujours retrouvé à partir de l'association Telegram enregistrée.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CreditMcpServerTools {

    private final CreditRequestService creditRequestService;
    private final TelegramLinkService telegramLinkService;
    private final Validator validator;

    @McpTool(description = "Soumettre une demande de crédit pour un client Telegram vérifié, après sa confirmation explicite.")
    public CreditRequestResponseDto submitCreditRequest(
            @McpToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId,
            @McpToolParam(description = "Montant du crédit en MAD") BigDecimal amount,
            @McpToolParam(description = "Durée du crédit en mois") Integer durationMonths) {
        return execute(() -> {
            TelegramLink link = requireLinkedUser(telegramUserId);
            CreateCreditRequestDto dto = new CreateCreditRequestDto(amount, durationMonths);
            validate(dto);
            return creditRequestService.submitRequest(
                    dto, link.getCustomerId(), link.getCustomerName(), SubmissionChannel.TELEGRAM);
        });
    }

    @McpTool(description = "Récupérer les demandes de crédit d'un client Telegram vérifié.")
    public List<CreditRequestResponseDto> getMyCreditRequests(
            @McpToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId) {
        return execute(() ->
                creditRequestService.getCustomerRequests(requireLinkedUser(telegramUserId).getCustomerId()));
    }

    @McpTool(description = "Récupérer le statut d'une demande de crédit par référence pour un client Telegram vérifié.")
    public CreditRequestResponseDto getCreditRequestStatus(
            @McpToolParam(description = "Identifiant Telegram vérifié") Long telegramUserId,
            @McpToolParam(description = "Référence de la demande") String reference) {
        return execute(() -> creditRequestService.getByReferenceForCustomer(
                reference, requireLinkedUser(telegramUserId).getCustomerId()));
    }

    /** Mêmes règles que le dépôt Angular, où elles sont appliquées par @Valid. */
    private void validate(CreateCreditRequestDto dto) {
        var violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            throw new BusinessRuleException(violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .collect(Collectors.joining(" ")));
        }
    }

    /** Les erreurs métier sont renvoyées au client ; le détail des erreurs techniques reste dans les logs. */
    private <T> T execute(Supplier<T> action) {
        try {
            return action.get();
        } catch (BusinessRuleException | ResourceNotFoundException | AccessDeniedException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("Erreur technique dans un outil MCP de crédit", e);
            throw new IllegalStateException("Service momentanément indisponible. Veuillez réessayer plus tard.");
        }
    }

    private TelegramLink requireLinkedUser(Long telegramUserId) {
        return telegramLinkService.findByTelegramUserId(telegramUserId)
                .orElseThrow(() -> new BusinessRuleException(
                        "Votre compte Telegram n'est pas associé à un compte E-Bank. Veuillez effectuer la liaison depuis l'application web."));
    }
}

package halima.idouaksim.ebankbot.credit;

import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TelegramCreditStateMachine {

    public enum State {
        IDLE,
        AWAITING_AMOUNT,
        AWAITING_DURATION,
        AWAITING_CONFIRMATION
    }

    public static class Session {
        public State state = State.IDLE;
        public BigDecimal amount;
        public Integer durationMonths;
    }

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:[\\s.,]\\d+)?)");
    private static final Pattern REF_PATTERN = Pattern.compile("(CR-[A-Z0-9]{4,10})", Pattern.CASE_INSENSITIVE);

    private final Map<Long, Session> sessions = new ConcurrentHashMap<>();
    private final Set<Integer> processedUpdates = ConcurrentHashMap.newKeySet();
    private final CreditServiceClient creditServiceClient;
    private final CreditMcpTools creditMcpTools;

    public TelegramCreditStateMachine(CreditServiceClient creditServiceClient, CreditMcpTools creditMcpTools) {
        this.creditServiceClient = creditServiceClient;
        this.creditMcpTools = creditMcpTools;
    }

    public boolean isDuplicateUpdate(Integer updateId) {
        if (updateId == null) return false;
        return !processedUpdates.add(updateId);
    }

    public Optional<String> handleMessage(Long telegramUserId, String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String trimmed = text.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);

        // 1. Handle /start <token> for Telegram account linking
        if (trimmed.startsWith("/start")) {
            String[] parts = trimmed.split("\\s+", 2);
            if (parts.length == 2 && !parts[1].isBlank()) {
                try {
                    creditServiceClient.verifyTelegramLink(parts[1].trim(), telegramUserId);
                    return Optional.of("Votre compte Telegram a été associé avec succès à votre espace E-Bank ! Vous pouvez maintenant demander un crédit ou suivre vos demandes.");
                } catch (HttpClientErrorException e) {
                    return Optional.of("Échec de l'association : le lien est invalide, expiré ou déjà utilisé. Veuillez générer un nouveau lien depuis votre espace E-Bank.");
                } catch (Exception e) {
                    return Optional.of("Service temporairement indisponible. Veuillez réessayer plus tard.");
                }
            }
            return Optional.of("Bienvenue sur E-Bank Bot ! Pour associer votre compte, utilisez le lien généré depuis votre espace client E-Bank.");
        }

        Session session = sessions.computeIfAbsent(telegramUserId, k -> new Session());

        // 2. Cancellation at any time
        if (lower.equals("annuler") || lower.equals("/cancel") || lower.equals("non") && session.state == State.AWAITING_CONFIRMATION) {
            if (session.state != State.IDLE) {
                resetSession(telegramUserId);
                return Optional.of("Votre demande de crédit a été annulée. Aucune demande n'a été enregistrée.");
            }
        }

        // 3. Active credit application state machine
        if (session.state == State.AWAITING_AMOUNT) {
            BigDecimal amount = parseNumber(trimmed);
            if (amount == null || amount.compareTo(new BigDecimal("1000")) < 0 || amount.compareTo(new BigDecimal("10000000")) > 0) {
                return Optional.of("Veuillez saisir un montant valide entre 1 000 MAD et 10 000 000 MAD (ou tapez 'annuler').");
            }
            session.amount = amount;
            session.state = State.AWAITING_DURATION;
            return Optional.of("Quelle est la durée souhaitée en mois ? (entre 3 et 360 mois)");
        }

        if (session.state == State.AWAITING_DURATION) {
            Integer dur = parseStrictInteger(trimmed);
            if (dur == null || dur < 3 || dur > 360) {
                return Optional.of("Veuillez saisir une durée entière valide entre 3 et 360 mois (ou tapez 'annuler').");
            }
            session.durationMonths = dur;
            session.state = State.AWAITING_CONFIRMATION;
            return Optional.of(String.format(
                    "Vous souhaitez demander un crédit de %s MAD sur %d mois. Confirmez-vous cette demande ? (Oui / Non)",
                    session.amount.stripTrailingZeros().toPlainString(),
                    session.durationMonths
            ));
        }

        if (session.state == State.AWAITING_CONFIRMATION) {
            if (isStrictConfirmation(lower)) {
                BigDecimal amount = session.amount;
                int duration = session.durationMonths;
                resetSession(telegramUserId);
                try {
                    CreditMcpTools.setCurrentTelegramUser(telegramUserId);
                    Map<String, Object> result = creditMcpTools.submitCreditRequest(amount, duration);
                    String reference = String.valueOf(result.get("reference"));
                    return Optional.of(String.format(
                            "Votre demande a été enregistrée. Référence : %s. Statut : En attente.",
                            reference
                    ));
                } catch (HttpClientErrorException e) {
                    return Optional.of("Impossible d'enregistrer la demande : " + extractErrorMessage(e));
                } catch (Exception e) {
                    return Optional.of("Erreur technique lors de l'enregistrement de votre demande. Veuillez réessayer.");
                } finally {
                    CreditMcpTools.clearCurrentTelegramUser();
                }
            } else {
                return Optional.of("Veuillez répondre par 'Oui' pour confirmer ou 'Non' / 'Annuler' pour annuler.");
            }
        }

        // 4. Intent detection when IDLE: credit tracking
        if (lower.contains("statut") || lower.contains("suivi") || lower.contains("mes demandes") || REF_PATTERN.matcher(trimmed).find()) {
            try {
                CreditMcpTools.setCurrentTelegramUser(telegramUserId);
                Matcher refMatcher = REF_PATTERN.matcher(trimmed);
                if (refMatcher.find()) {
                    String ref = refMatcher.group(1).toUpperCase(Locale.ROOT);
                    Map<String, Object> req = creditMcpTools.getCreditRequestStatus(ref);
                    return Optional.of(formatSingleRequest(req));
                } else {
                    List<Map<String, Object>> list = creditMcpTools.getMyCreditRequests();
                    if (list == null || list.isEmpty()) {
                        return Optional.of("Vous n'avez aucune demande de crédit enregistrée.");
                    }
                    StringBuilder sb = new StringBuilder("Voici vos demandes de crédit :\n");
                    for (Map<String, Object> req : list) {
                        sb.append("- ").append(formatSingleRequest(req)).append("\n");
                    }
                    return Optional.of(sb.toString().trim());
                }
            } catch (HttpClientErrorException.Forbidden e) {
                return Optional.of("Accès refusé : vous n'êtes pas autorisé à consulter cette demande.");
            } catch (HttpClientErrorException.NotFound e) {
                return Optional.of("Demande de crédit introuvable.");
            } catch (HttpClientErrorException e) {
                return Optional.of(extractErrorMessage(e));
            } catch (Exception e) {
                return Optional.of("Impossible de récupérer vos demandes pour le moment.");
            } finally {
                CreditMcpTools.clearCurrentTelegramUser();
            }
        }

        // 5. Intent detection when IDLE: new credit request
        if (lower.contains("crédit") || lower.contains("credit") || lower.contains("emprunter")) {
            session.state = State.AWAITING_AMOUNT;
            session.amount = null;
            session.durationMonths = null;
            return Optional.of("Quel montant souhaitez-vous emprunter ? (en MAD)");
        }

        return Optional.empty();
    }

    private void resetSession(Long telegramUserId) {
        sessions.remove(telegramUserId);
    }

    private boolean isStrictConfirmation(String lower) {
        if (lower.contains("ne ") || lower.contains("pas") || lower.contains("non")) {
            return false;
        }
        return lower.equals("oui")
                || lower.equals("oui, je confirme")
                || lower.equals("oui je confirme")
                || lower.equals("je confirme")
                || lower.equals("confirmer")
                || lower.equals("ok");
    }

    private BigDecimal parseNumber(String input) {
        String cleaned = input.replaceAll("\\s+", "").replace(",", ".");
        if (!cleaned.matches("^-?\\d+(\\.\\d+)?$")) {
            return null;
        }
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer parseStrictInteger(String input) {
        String cleaned = input.replaceAll("\\s+", "");
        if (!cleaned.matches("^-?\\d+$")) {
            return null;
        }
        try {
            return Integer.parseInt(cleaned);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String formatSingleRequest(Map<String, Object> req) {
        String ref = String.valueOf(req.get("reference"));
        String amount = String.valueOf(req.get("amount"));
        String status = translateStatus(String.valueOf(req.get("status")));
        return String.format("Votre demande %s de %s MAD est %s.", ref, amount, status);
    }

    private String translateStatus(String status) {
        return switch (status) {
            case "PENDING" -> "en attente";
            case "ACCEPTED" -> "acceptée";
            case "REJECTED" -> "refusée";
            default -> status;
        };
    }

    private String extractErrorMessage(HttpClientErrorException e) {
        String body = e.getResponseBodyAsString();
        if (body.contains("pas associé")) {
            return "Votre compte Telegram n'est pas associé à un compte E-Bank. Veuillez effectuer la liaison depuis l'application web.";
        }
        return "Opération refusée (" + e.getStatusCode().value() + ").";
    }
}

package halima.idouaksim.ebankbot.credit;

/** Refus renvoyé par un outil MCP de crédit ; le message peut être montré au client. */
public class CreditToolException extends RuntimeException {
    public CreditToolException(String message) {
        super(message);
    }
}

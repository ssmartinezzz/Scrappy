package ar.scraper.agent;

public class ProviderUnavailableException extends RuntimeException {

    public enum Reason {
        HTTP_ERROR,
        UNREACHABLE,
        INVALID_RESPONSE
    }

    private final Reason reason;

    public ProviderUnavailableException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public ProviderUnavailableException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}

package ar.scraper.promos;

public class LecturaFallidaException extends RuntimeException {
    public LecturaFallidaException(String message) {
        super(message);
    }

    public LecturaFallidaException(String message, Throwable cause) {
        super(message, cause);
    }
}

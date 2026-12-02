package ar.scraper.pages;

public class GamerFactoryPayloadException extends RuntimeException {
    public GamerFactoryPayloadException(String detalle) {
        super("Gamer Factory: search JSON inesperado — " + detalle);
    }
}

package ar.scraper.pages;

public class KevingstonPayloadException extends RuntimeException {
    public KevingstonPayloadException(String detalle) {
        super("Kevingston: products JSON inesperado — " + detalle);
    }
}

package ar.scraper.pages;

public class SfccPayloadException extends RuntimeException {
    public SfccPayloadException(String detalle) {
        super("SFCC: listado inesperado — " + detalle);
    }
}

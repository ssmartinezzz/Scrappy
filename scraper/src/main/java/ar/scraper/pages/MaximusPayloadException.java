package ar.scraper.pages;

public class MaximusPayloadException extends RuntimeException {
    public MaximusPayloadException(String dPrefix) {
        super("Maximus API devolvió un payload inesperado (posible session/module gate), primeros 120 chars: "
                + dPrefix);
    }
}

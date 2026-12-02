package ar.scraper.pages;

public class PrestashopPayloadException extends RuntimeException {
    public PrestashopPayloadException(String detalle) {
        super("PrestaShop: listing JSON inesperado — " + detalle);
    }
}

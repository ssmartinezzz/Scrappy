package ar.scraper.pages;

public class OdooPayloadException extends RuntimeException {
    public OdooPayloadException(String detalle) {
        super("Odoo: listado inesperado — " + detalle);
    }
}

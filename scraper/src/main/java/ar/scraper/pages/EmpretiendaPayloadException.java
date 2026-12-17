package ar.scraper.pages;

public class EmpretiendaPayloadException extends RuntimeException {
    public EmpretiendaPayloadException(String detalle) {
        super("Empretienda: payload inesperado — " + detalle);
    }
}

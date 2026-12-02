package ar.scraper.notificaciones;

public record FalloDeEnvio(Reclamo reclamo, String error, boolean permanente) {

    public FalloDeEnvio(Reclamo reclamo, String error) {
        this(reclamo, error, false);
    }
}

package ar.scraper.notificaciones;

public record Entrega(String error, boolean permanente) {

    private static final Entrega OK = new Entrega(null, false);

    public static Entrega ok() {
        return OK;
    }

    public static Entrega fallo(String error) {
        return new Entrega(error, false);
    }

    public static Entrega rechazo(String error) {
        return new Entrega(error, true);
    }

    public boolean enviada() {
        return error == null;
    }
}

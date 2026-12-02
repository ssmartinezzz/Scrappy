package ar.scraper.notificaciones;

public record CorreoDirigido(String destino, CorreoRenderizado correo, String claveMensaje, String enlaceBaja) {

    public CorreoDirigido(String destino, CorreoRenderizado correo, String claveMensaje) {
        this(destino, correo, claveMensaje, null);
    }

    public CorreoDirigido(String destino, CorreoRenderizado correo) {
        this(destino, correo, null, null);
    }
}

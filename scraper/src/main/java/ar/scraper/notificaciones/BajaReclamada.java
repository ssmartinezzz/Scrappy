package ar.scraper.notificaciones;

import java.util.UUID;

public record BajaReclamada(long id, UUID usuarioId, String email, String url, String nombre,
                            String sitio, double precioAnterior, double precioNuevo, int intentos) {

    public Reclamo reclamo() {
        return new Reclamo(id, intentos);
    }
}

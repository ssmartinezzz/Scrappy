package ar.scraper.notificaciones;

import java.util.Optional;
import java.util.UUID;

public interface PreferenciaAvisosPort {

    Optional<PreferenciaAvisos> leer(UUID usuarioId);

    boolean actualizar(UUID usuarioId, boolean notificarBajasPrecio);
}

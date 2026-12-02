package ar.scraper.notificaciones;

import java.time.Duration;
import java.util.Collection;
import java.util.List;

public interface NotificacionOutboxPort {

    default List<BajaReclamada> reclamar(int maxDestinatarios, int maxIntentos, Duration lease) {
        return reclamar(maxDestinatarios, maxIntentos, lease, 0);
    }

    List<BajaReclamada> reclamar(int maxDestinatarios, int maxIntentos, Duration lease, int topePorMinuto);

    void marcarEnviadas(Collection<Reclamo> reclamos);

    void registrarFallos(Collection<FalloDeEnvio> fallos, int maxIntentos, Duration backoffBase);

    int purgarTerminadas(Duration retencion);
}

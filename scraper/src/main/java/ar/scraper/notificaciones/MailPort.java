package ar.scraper.notificaciones;

import java.util.List;
import java.util.Map;

public interface MailPort {

    Map<String, Entrega> enviar(List<CorreoDirigido> correos);

    default EstadoSmtp probarConexion() {
        return EstadoSmtp.noConfigurado();
    }
}

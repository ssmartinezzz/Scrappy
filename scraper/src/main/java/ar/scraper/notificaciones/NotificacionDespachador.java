package ar.scraper.notificaciones;

import java.util.List;
import java.util.Map;

public interface NotificacionDespachador {

    Map<String, Entrega> despachar(Map<String, List<BajaReclamada>> bajasPorDestinatario);
}

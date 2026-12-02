package ar.scraper.catalog;

import java.util.List;
import java.util.Map;

public interface HistorialPort {

    List<Map<String, Object>> cargarHistorial(String url);

    List<HistorialEntry> getHistorialPrecios(String url);

    Map<String, List<HistorialEntry>> getHistorialPrecios(List<String> urls);
}

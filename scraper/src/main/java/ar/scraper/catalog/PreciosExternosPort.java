package ar.scraper.catalog;

import java.util.List;
import java.util.Map;

public interface PreciosExternosPort {

    void guardarPreciosExternos(String productoUrl, String sitio,
                                List<Map<String, Object>> resultados);

    List<Map<String, Object>> cargarPreciosExternos(String productoUrl);
}

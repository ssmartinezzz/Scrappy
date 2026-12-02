package ar.scraper.catalog;

import java.util.List;
import java.util.Map;

public interface HistorialImportPort {

    int importarCambios(Map<String, List<HistorialEntry>> cambiosPorUrl);
}

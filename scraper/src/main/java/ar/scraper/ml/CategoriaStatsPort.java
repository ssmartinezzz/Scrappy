package ar.scraper.ml;

import ar.scraper.catalog.CategoriaStats;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

public interface CategoriaStatsPort {

    void guardarCategoriaStats(JsonNode statsNode);

    void guardarGruposStats(JsonNode statsNode);

    Map<String, CategoriaStats> cargarCategoriaStats();
}

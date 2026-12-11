package ar.scraper.catalog;

import java.util.Collection;
import java.util.Map;

public interface GrupoStatsPort {

    GrupoStatsPort VACIO = grupos -> Map.of();

    Map<String, GrupoStats> paraGrupos(Collection<String> grupos);
}

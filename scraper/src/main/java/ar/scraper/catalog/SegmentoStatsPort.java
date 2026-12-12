package ar.scraper.catalog;

import java.util.Collection;
import java.util.Map;

public interface SegmentoStatsPort {

    SegmentoStatsPort VACIO = slugs -> Map.of();

    Map<String, SegmentoConStats> paraSegmentos(Collection<String> slugs);
}

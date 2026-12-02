package ar.scraper.web;

import ar.scraper.classification.SiteClassification;
import ar.scraper.config.ScraperConfig.SiteConfig;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class OrdenDeSitios {

    private OrdenDeSitios() {}

    static List<SiteConfig> masLargosPrimero(List<SiteConfig> sitios,
                                             Map<String, Long> duracionesPorClave) {
        return sitios.stream()
                .sorted(Comparator.comparingLong((SiteConfig s) -> duracionesPorClave
                        .getOrDefault(SiteClassification.sitioKey(s.nombre()), Long.MAX_VALUE))
                        .reversed())
                .toList();
    }
}

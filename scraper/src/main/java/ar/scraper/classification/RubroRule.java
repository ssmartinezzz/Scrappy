package ar.scraper.classification;

import java.util.Optional;

@FunctionalInterface
interface RubroRule {

    record Entrada(SiteRegistry.Sitio sitio, String categoria, String subCategoria, String rubroExistente) {}

    Optional<String> aplicar(Entrada entrada);
}

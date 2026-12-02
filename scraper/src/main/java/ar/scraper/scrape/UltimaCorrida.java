package ar.scraper.scrape;

import ar.scraper.classification.SiteClassification;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public record UltimaCorrida(UUID uuid, Instant finishedAt, List<SitioFallido> fallidos) {

    public static final String ERROR_DEADLINE_GLOBAL = "Deadline global";

    public record SitioFallido(String sitio, String error, boolean porDeadline) { }

    public UltimaCorrida conNombresDelRegistro(Collection<String> nombresRegistro) {
        Map<String, String> porKey = nombresRegistro.stream().collect(Collectors.toMap(
                SiteClassification::sitioKey, Function.identity(), (a, b) -> a));
        List<SitioFallido> renombrados = fallidos.stream()
                .map(f -> new SitioFallido(
                        porKey.getOrDefault(SiteClassification.sitioKey(f.sitio()), f.sitio()),
                        f.error(), f.porDeadline()))
                .toList();
        return new UltimaCorrida(uuid, finishedAt, renombrados);
    }
}

package ar.scraper.security;

import java.util.Locale;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

final class Placeholders {

    private static final Set<String> EXACTOS = Set.of(
            "cambiame-por-una-password-real",
            "replace-me-with-random-too",
            "replace-me-with-at-least-32-bytes-of-random");

    private static final Set<String> MARCADORES = Set.of("cambiame", "replace-me");

    private Placeholders() {
    }

    static boolean isExample(String valor) {
        if (StringUtils.isBlank(valor)) {
            return false;
        }
        String normalizado = valor.toLowerCase(Locale.ROOT);
        if (EXACTOS.contains(normalizado)) {
            return true;
        }
        return MARCADORES.stream().anyMatch(normalizado::contains);
    }
}

package ar.scraper.tipoproducto;

import ar.scraper.aggregator.text.AccentStripper;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class MarcaPropia {

    private static final Pattern SEPARADOR = Pattern.compile("[^a-z0-9]+");

    private MarcaPropia() {
    }

    static Optional<String> de(String marca) {
        String compacta = SEPARADOR.matcher(normal(marca)).replaceAll("");
        return compacta.isEmpty() ? Optional.empty() : Optional.of(compacta);
    }

    static Set<String> palabras(String marca) {
        return SEPARADOR.splitAsStream(normal(marca)).filter(w -> !w.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    private static String normal(String marca) {
        return AccentStripper.strip(StringUtils.defaultString(marca).toLowerCase(Locale.ROOT));
    }
}

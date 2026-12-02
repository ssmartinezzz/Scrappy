package ar.scraper.aggregator.normalize;

import java.util.Locale;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;

public final class CategoryAliases {

    private CategoryAliases() {
    }

    private static final Map<String, String> ALIAS = Map.ofEntries(
            Map.entry("abrigos", "Campera"),
            Map.entry("coat", "Campera"),
            Map.entry("bufandon", "Bufanda"),
            Map.entry("remeron", "Remera"),
            Map.entry("mini", "Bolso"),
            Map.entry("neceser", "Bolso"),
            Map.entry("pc", "PC"),
            Map.entry("porta", "Otros"),
            Map.entry("cooling", "Otros"),
            Map.entry("tarjetas", "Otros"),
            Map.entry("indumentaria", "Otros")
    );

    public static String canonical(String valor) {
        if (StringUtils.isBlank(valor)) return null;
        return ALIAS.get(valor.trim().toLowerCase(Locale.ROOT));
    }

    public static Map<String, String> todos() {
        return ALIAS;
    }
}

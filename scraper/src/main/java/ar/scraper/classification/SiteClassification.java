package ar.scraper.classification;

import java.util.Set;

public final class SiteClassification {

    private SiteClassification() {}

    public static final Set<String> GYM_SITIOS = Set.of(
        "bulks", "fuark", "monkyforce", "fursten", "baesics", "ayrun", "lufit"
    );

    public static final Set<String> GYM_MARCAS = Set.of(
        "nike", "adidas", "puma", "champion", "under armour", "reebok"
    );

    public static final Set<String> GYM_PICKS_MARCAS = Set.of("under armour");

    public static boolean esMarcaGymPicks(String sitio, String marca) {
        return GYM_SITIOS.contains(sitioKey(sitio))
                || (marca != null && GYM_PICKS_MARCAS.contains(marca.trim().toLowerCase()));
    }

    public static String sitioKey(String sitio) {
        return (sitio != null ? sitio : "").toLowerCase().replaceAll("[^a-z0-9]", "");
    }
}

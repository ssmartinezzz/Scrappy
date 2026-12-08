package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.Set;

public final class EligibilityPolicy {

    private static final Set<String> DEPORTES_SIN_VETO = Set.of("running", "handball", "escalada");

    private EligibilityPolicy() {}

    private static boolean infantil(Product p) {
        return "infantil".equalsIgnoreCase(StringUtils.trimToEmpty(p.genero()));
    }

    public static boolean elegible(Product p) {
        if (p == null) return false;
        if (infantil(p)) return false;
        return StringUtils.isBlank(p.deporte()) || DEPORTES_SIN_VETO.contains(p.deporte().trim());
    }

    public static boolean elegibleEnFiltroDeDeporte(Product p) {
        return p != null && StringUtils.isNotBlank(p.deporte()) && !infantil(p);
    }

    public static boolean elegibleEnFeed(Product p) {
        if (p == null) return false;
        return elegible(p)
            || ("juguetes".equalsIgnoreCase(p.rubro()) && StringUtils.isBlank(p.deporte()));
    }
}

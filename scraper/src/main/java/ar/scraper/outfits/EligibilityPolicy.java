package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

public final class EligibilityPolicy {

    private EligibilityPolicy() {}

    public static boolean elegible(Product p) {
        if (p == null) return false;
        if ("infantil".equalsIgnoreCase(StringUtils.trimToEmpty(p.genero()))) return false;
        return StringUtils.isBlank(p.deporte());
    }

    public static boolean elegibleEnFeed(Product p) {
        if (p == null) return false;
        return elegible(p)
            || ("juguetes".equalsIgnoreCase(p.rubro()) && StringUtils.isBlank(p.deporte()));
    }
}

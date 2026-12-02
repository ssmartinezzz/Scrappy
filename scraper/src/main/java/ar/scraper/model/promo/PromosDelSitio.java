package ar.scraper.model.promo;

import java.util.List;

public record PromosDelSitio(boolean leido, List<PromoFinanciacion> promos) {

    public static final PromosDelSitio NO_LEIDO = new PromosDelSitio(false, List.of());

    public PromosDelSitio {
        promos = promos == null ? List.of() : List.copyOf(promos);
    }

    public static PromosDelSitio leidas(List<PromoFinanciacion> promos) {
        return new PromosDelSitio(true, promos);
    }
}

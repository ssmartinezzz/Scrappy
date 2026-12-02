package ar.scraper.catalog;

import ar.scraper.model.promo.PromoVigente;

import java.util.List;

public record PromoPagina(List<PromoVigente> promos, long total) {

    public PromoPagina {
        promos = promos == null ? List.of() : List.copyOf(promos);
    }
}

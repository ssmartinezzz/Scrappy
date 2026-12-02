package ar.scraper.promos;

import ar.scraper.model.promo.PromosDelSitio;

import java.time.LocalDate;

public interface SitePromoSource {

    SitePromoSource NINGUNA = (baseUrl, web, hoy) -> PromosDelSitio.NO_LEIDO;

    PromosDelSitio leer(String baseUrl, PaginaWeb web, LocalDate hoy);
}

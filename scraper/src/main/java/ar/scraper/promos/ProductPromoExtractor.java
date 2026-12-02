package ar.scraper.promos;

import ar.scraper.model.promo.PromoFinanciacion;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.List;

public interface ProductPromoExtractor {

    List<PromoFinanciacion> extraer(JsonNode payload, LocalDate hoy);
}

package ar.scraper.promos;

import ar.scraper.model.promo.Alcance;
import ar.scraper.model.promo.PromoFinanciacion;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.List;

public final class InproPromoExtractor implements ProductPromoExtractor {

    @Override
    public List<PromoFinanciacion> extraer(JsonNode producto, LocalDate hoy) {
        JsonNode d = producto.path("seo_description");
        String texto = StringUtils.defaultIfBlank(d.path("es").asText(""), d.path("value").asText(""));
        return PromoTextParser.parsear(texto, Alcance.PRODUCTO, hoy);
    }
}

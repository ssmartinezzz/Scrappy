package ar.scraper.model.promo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PromoVigente(String sitio, String medio, TipoMedio tipoMedio, String red, TipoPromo tipo,
                           Integer cuotas, BigDecimal pct, Alcance alcance, LocalDate vigenciaDesde,
                           LocalDate vigenciaHasta, String textoFuente, Instant vistoAt) {
}

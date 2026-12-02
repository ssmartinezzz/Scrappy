package ar.scraper.promos;

import ar.scraper.model.promo.Alcance;
import ar.scraper.model.promo.PromoFinanciacion;
import ar.scraper.model.promo.TipoPromo;

import java.math.BigDecimal;
import java.util.Optional;

final class PromosDeProducto {

    private PromosDeProducto() {}

    static Optional<PromoFinanciacion> cuotasSinInteres(String medioCrudo, int cuotas) {
        return MediosDePago.resolver(medioCrudo).map(m -> cuotasSinInteres(m, cuotas));
    }

    static PromoFinanciacion cuotasSinInteresGenericas(int cuotas) {
        return cuotasSinInteres(MediosDePago.resolver("Tarjeta de crédito").orElseThrow(), cuotas);
    }

    static PromoFinanciacion descuento(String medioCrudo, BigDecimal pct) {
        MedioPago m = MediosDePago.resolver(medioCrudo).orElseThrow();
        return new PromoFinanciacion(m.nombre(), m.tipo(), TipoPromo.DESCUENTO, null, pct, Alcance.PRODUCTO,
                null, null, null);
    }

    private static PromoFinanciacion cuotasSinInteres(MedioPago m, int cuotas) {
        return new PromoFinanciacion(m.nombre(), m.tipo(), TipoPromo.CUOTAS_SIN_INTERES, cuotas, null,
                Alcance.PRODUCTO, null, null, null);
    }
}

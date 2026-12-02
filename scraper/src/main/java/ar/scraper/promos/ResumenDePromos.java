package ar.scraper.promos;

import ar.scraper.model.promo.PromoVigente;
import ar.scraper.model.promo.TipoPromo;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class ResumenDePromos {

    private static final List<String> PRIORIDAD = List.of("Mercado Pago", "Transferencia", "Santander");

    private static final Comparator<PromoVigente> POR_UTILIDAD = Comparator
            .comparingInt((PromoVigente p) -> rango(p.tipo()))
            .thenComparing(p -> pctOrdenable(p))
            .thenComparing(p -> -(p.cuotas() == null ? 0 : p.cuotas()))
            .thenComparing(p -> rangoMedio(p.medio()))
            .thenComparing(PromoVigente::medio)
            .thenComparing(p -> p.red() == null ? "" : p.red());

    private ResumenDePromos() {}

    public static List<PromoVigente> ordenar(List<PromoVigente> promos) {
        return promos.stream().sorted(POR_UTILIDAD).toList();
    }

    public static Optional<PromoVigente> mejor(List<PromoVigente> promos) {
        return promos.stream().filter(p -> p.tipo() != TipoPromo.RECARGO).min(POR_UTILIDAD);
    }

    public static List<String> medios(List<PromoVigente> promos) {
        return promos.stream().map(PromoVigente::medio).distinct()
                .sorted(Comparator.comparingInt(ResumenDePromos::rangoMedio).thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    private static BigDecimal pctOrdenable(PromoVigente p) {
        BigDecimal pct = p.pct() == null ? BigDecimal.ZERO : p.pct();
        return p.tipo() == TipoPromo.RECARGO ? pct : pct.negate();
    }

    private static int rango(TipoPromo tipo) {
        return switch (tipo) {
            case DESCUENTO -> 0;
            case CUOTAS_SIN_INTERES -> 1;
            case RECARGO -> 2;
        };
    }

    private static int rangoMedio(String medio) {
        int i = PRIORIDAD.indexOf(medio);
        return i < 0 ? PRIORIDAD.size() : i;
    }
}

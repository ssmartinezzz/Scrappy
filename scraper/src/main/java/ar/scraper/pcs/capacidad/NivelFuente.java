package ar.scraper.pcs.capacidad;

import ar.scraper.pcs.TechSpecs;

import java.util.List;

/** Power supplies by rated watts; the tiers follow where the real catalogue clusters (500, 550-650, 700-850, 1000+). */
public final class NivelFuente extends NivelPorEscalones {

    private static final List<Escalon> ESCALONES = List.of(
            escalon("500w", "Hasta 500 W", 1, 540),
            escalon("650w", "550–650 W", 541, 675),
            escalon("850w", "700–850 W", 676, 950),
            escalon("1000w", "1000 W o más", 951, Integer.MAX_VALUE));

    @Override
    public String categoria() {
        return "Fuente";
    }

    @Override
    public int valor(TechSpecs specs) {
        return specs.watts();
    }

    @Override
    public String titulo() {
        return "Potencia";
    }

    @Override
    List<Escalon> escalones() {
        return ESCALONES;
    }
}

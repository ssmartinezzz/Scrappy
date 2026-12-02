package ar.scraper.pcs.capacidad;

import ar.scraper.pcs.TechSpecs;

import java.util.List;

/** Coolers by radiator length in mm; only a liquid cooler states one, so the other subs of Cooler have no buckets. */
public final class NivelLiquida extends NivelPorEscalones {

    private static final List<Escalon> ESCALONES = List.of(
            escalon("120mm", "120 / 140 mm", 1, 200),
            escalon("240mm", "240 mm", 201, 260),
            escalon("280mm", "280 mm", 261, 320),
            escalon("360mm", "360 mm o más", 321, Integer.MAX_VALUE));

    @Override
    public String categoria() {
        return "Cooler";
    }

    @Override
    public int valor(TechSpecs specs) {
        return specs.radiadorMm();
    }

    @Override
    public String titulo() {
        return "Radiador";
    }

    @Override
    List<Escalon> escalones() {
        return ESCALONES;
    }
}

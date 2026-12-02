package ar.scraper.pcs.capacidad;

import java.util.List;

/** RAM by total kit size. */
public final class NivelRam extends NivelPorEscalones {

    private static final List<Escalon> ESCALONES = List.of(
            escalon("4gb", "4 GB o menos", 1, 4),
            escalon("8gb", "8 GB", 6, 11),
            escalon("16gb", "16 GB", 12, 23),
            escalon("32gb", "32 GB", 24, 47),
            escalon("64gb", "64 GB o más", 48, Integer.MAX_VALUE));

    @Override
    public String categoria() {
        return "RAM";
    }

    @Override
    List<Escalon> escalones() {
        return ESCALONES;
    }
}

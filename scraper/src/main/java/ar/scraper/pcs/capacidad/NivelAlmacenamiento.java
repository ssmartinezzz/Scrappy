package ar.scraper.pcs.capacidad;

import java.util.List;

/** Storage by nominal size: a 240/250/256 GB drive is the "250 GB" bucket, a 960/1024 GB one is "1 TB". */
public final class NivelAlmacenamiento extends NivelPorEscalones {

    private static final List<Escalon> ESCALONES = List.of(
            escalon("128gb", "128 GB o menos", 1, 128),
            escalon("250gb", "250 GB", 200, 300),
            escalon("500gb", "500 GB", 400, 600),
            escalon("1tb", "1 TB", 900, 1100),
            escalon("2tb", "2 TB", 1800, 2200),
            escalon("4tb", "4 TB", 3600, 4400),
            escalon("6tb", "5 o 6 TB", 5000, 6500),
            escalon("8tb", "8 TB o más", 7000, Integer.MAX_VALUE));

    @Override
    public String categoria() {
        return "Almacenamiento";
    }

    @Override
    List<Escalon> escalones() {
        return ESCALONES;
    }
}

package ar.scraper.pcs.capacidad;

import java.util.List;

/** GPU by VRAM: each real card size is its own bucket, with open ends so no value is dropped. */
public final class NivelGpu extends NivelPorEscalones {

    private static final List<Escalon> ESCALONES = List.of(
            escalon("2gb", "2 GB o menos", 1, 2),
            escalon("4gb", "4 GB", 3, 4),
            escalon("6gb", "6 GB", 5, 6),
            escalon("8gb", "8 GB", 7, 8),
            escalon("10gb", "10 GB", 9, 10),
            escalon("12gb", "12 GB", 11, 12),
            escalon("16gb", "16 GB", 13, 16),
            escalon("20gb", "20 GB", 17, 20),
            escalon("24gb", "24 GB o más", 21, Integer.MAX_VALUE));

    @Override
    public String categoria() {
        return "GPU";
    }

    @Override
    List<Escalon> escalones() {
        return ESCALONES;
    }
}

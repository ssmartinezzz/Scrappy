package ar.scraper.scrape;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CorridaInterrumpida(
        long runId,
        UUID uuid,
        Instant startedAt,
        List<String> atendidos,
        List<String> pendientes,
        List<String> salteados) {

    public boolean soloFaltaLaPasadaFinal() {
        return pendientes.isEmpty();
    }
}

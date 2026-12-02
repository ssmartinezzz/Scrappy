package ar.scraper.notificaciones;

import java.time.Duration;

public record RelayConfig(int lote, int maxIntentos, Duration lease, Duration backoffBase,
                          int maxPorMinuto, Duration retencion, Duration cadaPurga) {

    public static RelayConfig porDefecto() {
        return new RelayConfig(200, 5, Duration.ofSeconds(300), Duration.ofSeconds(60),
                0, Duration.ofDays(30), Duration.ofHours(6));
    }

    public RelayConfig conLote(int nuevo) {
        return new RelayConfig(nuevo, maxIntentos, lease, backoffBase, maxPorMinuto, retencion, cadaPurga);
    }

    public RelayConfig conMaxPorMinuto(int nuevo) {
        return new RelayConfig(lote, maxIntentos, lease, backoffBase, nuevo, retencion, cadaPurga);
    }
}

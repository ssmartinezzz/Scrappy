package ar.scraper.catalog;

import java.time.Duration;
import java.time.Instant;

public enum EstadoStock {
    EN_STOCK("en_stock"), SIN_STOCK("sin_stock"), DESCONOCIDO("desconocido");

    private final String wire;

    EstadoStock(String wire) { this.wire = wire; }

    public String wire() { return wire; }

    public static EstadoStock de(Boolean enStock, Instant stockChequeadoAt, Instant ahora, Duration vigencia) {
        if (enStock == null || stockChequeadoAt == null) return DESCONOCIDO;
        if (stockChequeadoAt.isBefore(ahora.minus(vigencia))) return DESCONOCIDO;
        return enStock ? EN_STOCK : SIN_STOCK;
    }
}

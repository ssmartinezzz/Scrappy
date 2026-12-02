package ar.scraper.catalog;

import ar.scraper.model.Product;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class PoliticaStock {

    public static final Duration VIGENCIA_PREDETERMINADA = Duration.ofDays(7);

    private final Clock clock;
    private final Duration vigencia;
    private volatile Filtrado filtrado;

    public PoliticaStock(Clock clock, Duration vigencia) {
        this.clock = clock;
        this.vigencia = vigencia;
    }

    public static PoliticaStock porDefecto() {
        return new PoliticaStock(Clock.systemUTC(), VIGENCIA_PREDETERMINADA);
    }

    public EstadoStock estado(Product p) {
        return EstadoStock.de(p.enStock(), p.stockChequeadoAt(), clock.instant(), vigencia);
    }

    public Instant corte() {
        return clock.instant().minus(vigencia);
    }

    public List<Product> candidatos(List<Product> productos, boolean incluirSinStock) {
        if (incluirSinStock) return productos;
        Instant ahora = clock.instant();
        int primero = -1;
        for (int i = 0; i < productos.size(); i++) {
            if (sinStock(productos.get(i), ahora)) { primero = i; break; }
        }
        if (primero < 0) return productos;
        List<Product> quedan = new ArrayList<>(productos.subList(0, primero));
        for (int i = primero + 1; i < productos.size(); i++) {
            Product p = productos.get(i);
            if (!sinStock(p, ahora)) quedan.add(p);
        }
        return quedan;
    }

    public List<Product> candidatosDelCatalogo(List<Product> catalogo, boolean incluirSinStock) {
        if (incluirSinStock) return catalogo;
        Instant ahora = clock.instant();
        Filtrado f = filtrado;
        if (f != null && f.origen == catalogo && !ahora.isBefore(f.calculadoEn) && !ahora.isAfter(f.validoHasta)) {
            return f.candidatos;
        }
        List<Product> candidatos = candidatos(catalogo, false);
        Instant validoHasta = Instant.MAX;
        if (candidatos != catalogo) {
            for (Product p : catalogo) {
                if (sinStock(p, ahora)) {
                    Instant vence = p.stockChequeadoAt().plus(vigencia);
                    if (vence.isBefore(validoHasta)) validoHasta = vence;
                }
            }
        }
        filtrado = new Filtrado(catalogo, candidatos, ahora, validoHasta);
        return candidatos;
    }

    private record Filtrado(List<Product> origen, List<Product> candidatos, Instant calculadoEn, Instant validoHasta) {}

    private boolean sinStock(Product p, Instant ahora) {
        return Boolean.FALSE.equals(p.enStock())
                && EstadoStock.de(p.enStock(), p.stockChequeadoAt(), ahora, vigencia) == EstadoStock.SIN_STOCK;
    }
}

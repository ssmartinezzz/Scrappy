package ar.scraper.mercado;

public record PrecioDeCategoria(
        String categoria,
        int productos,
        int tiendas,
        double masCarosPct,
        Percentiles precios
) {}

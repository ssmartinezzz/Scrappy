package ar.scraper.mercado;

public record GrupoDescuento(
        String rubro,
        String sitio,
        int tachados,
        int confirmados,
        int dudosos,
        int enMinimo
) {}

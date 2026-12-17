package ar.scraper.mercado;

public record GrupoMovimiento(
        String rubro,
        String categoria,
        int comparables,
        int tiendas,
        double subenPct,
        double bajanPct,
        double cambioPct,
        Double subaTipicaPct,
        Double bajaTipicaPct
) {}

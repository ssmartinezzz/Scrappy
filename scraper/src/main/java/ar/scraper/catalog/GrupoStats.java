package ar.scraper.catalog;

public record GrupoStats(
        String etiqueta,
        int n,
        long mean,
        long median,
        long mode,
        long std,
        double cv,
        long q1,
        long q3,
        long iqr,
        long mad,
        long fenceLow,
        long fenceHigh
) {
}

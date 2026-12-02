package ar.scraper.indices;

public record Deflactor(double factor, Confianza confianza, int diasExtrapolados) {
    public static final Deflactor NEUTRO = new Deflactor(1.0, Confianza.SIN_DATOS, 0);
}

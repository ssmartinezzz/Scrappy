package ar.scraper.model.atributos;

public record AtributosTelevisor(double pulgadas, int watts) implements Atributos {

    public static final String CATEGORIA = "TV y Audio";
    public static final String SUB_TELEVISOR = "Televisor";

    public AtributosTelevisor {
        if (pulgadas < 0.0) pulgadas = 0.0;
        if (watts < 0) watts = 0;
    }
}

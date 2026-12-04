package ar.scraper.model.atributos;

public record AtributosTelevisor(double pulgadas) implements Atributos {

    public static final String CATEGORIA = "TV y Audio";
    public static final String SUB_TELEVISOR = "Televisor";

    public AtributosTelevisor {
        if (pulgadas < 0.0) pulgadas = 0.0;
    }
}

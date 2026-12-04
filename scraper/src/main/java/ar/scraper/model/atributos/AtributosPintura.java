package ar.scraper.model.atributos;

public record AtributosPintura(double litros) implements Atributos {

    public static final String CATEGORIA = "Pintura";

    public AtributosPintura {
        if (litros < 0.0) litros = 0.0;
    }
}

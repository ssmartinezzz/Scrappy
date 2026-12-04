package ar.scraper.model.atributos;

public record AtributosColchon(int anchoCm, int largoCm, int altoCm) implements Atributos {

    public static final String CATEGORIA = "Colchón";

    public AtributosColchon {
        if (anchoCm < 0) anchoCm = 0;
        if (largoCm < 0) largoCm = 0;
        if (altoCm < 0) altoCm = 0;
    }
}

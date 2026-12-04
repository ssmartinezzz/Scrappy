package ar.scraper.model.atributos;

public record AtributosHeladera(int litros) implements Atributos {

    public static final String CATEGORIA = "Heladera";

    public AtributosHeladera {
        if (litros < 0) litros = 0;
    }
}

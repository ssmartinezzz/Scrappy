package ar.scraper.model.atributos;

public record AtributosDesodorante(int volumenMl) implements Atributos {

    public static final String CATEGORIA = "Desodorante";

    public AtributosDesodorante {
        if (volumenMl < 0) volumenMl = 0;
    }
}

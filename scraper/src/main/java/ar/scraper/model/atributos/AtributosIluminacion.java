package ar.scraper.model.atributos;

public record AtributosIluminacion(double watts) implements Atributos {

    public static final String CATEGORIA = "Iluminación";

    public AtributosIluminacion {
        if (watts < 0.0) watts = 0.0;
    }
}

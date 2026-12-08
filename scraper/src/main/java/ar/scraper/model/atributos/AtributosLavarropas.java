package ar.scraper.model.atributos;

public record AtributosLavarropas(double cargaKg) implements Atributos {

    public static final String CATEGORIA = "Lavarropas";

    public AtributosLavarropas {
        if (cargaKg < 0.0) cargaKg = 0.0;
    }
}

package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosLavarropas(double cargaKg) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of("Lavarropas", "Secarropas", "Lavavajillas");

    public AtributosLavarropas {
        if (cargaKg < 0.0) cargaKg = 0.0;
    }
}

package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosElectro(int watts, double litros) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of(
            "Pequeño Electrodoméstico", "Calefactor", "Aspiradora", "Cocina y Horno");

    public AtributosElectro {
        if (watts < 0) watts = 0;
        if (litros < 0.0) litros = 0.0;
    }
}

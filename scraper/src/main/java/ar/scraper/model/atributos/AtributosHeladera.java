package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosHeladera(int litros) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of("Heladera", "Freezer", "Cava y Exhibidora");

    public AtributosHeladera {
        if (litros < 0) litros = 0;
    }
}

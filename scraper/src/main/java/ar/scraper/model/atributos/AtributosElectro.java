package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosElectro(int watts, double litros) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of(
            "Pequeño Electrodoméstico", "Calefactor", "Aspiradora", "Cocina y Horno",
            "Cafetera", "Licuadora y Procesadora", "Batidora y Mixer", "Freidora de Aire", "Pava Eléctrica", "Tostadora y Sandwichera", "Cuidado Personal", "Plancha y Costura", "Balanza", "Cocina", "Horno", "Anafe", "Microondas");

    public AtributosElectro {
        if (watts < 0) watts = 0;
        if (litros < 0.0) litros = 0.0;
    }
}

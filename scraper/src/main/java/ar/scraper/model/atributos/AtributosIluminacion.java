package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosIluminacion(double watts) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of("Iluminación", "Lámpara y Aplique", "Lamparita", "Reflector",
            "Iluminación de Exterior", "Tira LED y Accesorio de Iluminación");

    public AtributosIluminacion {
        if (watts < 0.0) watts = 0.0;
    }
}

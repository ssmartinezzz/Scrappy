package ar.scraper.pcs.capacidad;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

import java.util.List;
import java.util.Optional;

public interface NivelCapacidad {

    record Cubeta(String slug, String label) {}

    String categoria();

    List<Cubeta> cubetas();

    default int valor(TechSpecs specs) {
        return specs.capacidadGb();
    }

    default String titulo() {
        return "Capacidad";
    }

    Optional<Cubeta> cubetaDe(int valor);
}

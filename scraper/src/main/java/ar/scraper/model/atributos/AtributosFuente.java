package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosFuente(
        int watts,
        Certificacion certificacion) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .watts(watts)
                .certificacion(certificacion)
                .build();
    }
}

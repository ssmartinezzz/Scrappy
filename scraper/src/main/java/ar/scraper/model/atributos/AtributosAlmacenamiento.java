package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

public record AtributosAlmacenamiento(
        int capacidadGb,
        TipoAlmacenamiento tipoAlmacenamiento) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .capacidadGb(capacidadGb)
                .tipoAlmacenamiento(tipoAlmacenamiento)
                .build();
    }
}

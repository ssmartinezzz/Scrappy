package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosGabinete(
        String formFactor,
        TamanioGabinete tamanioGabinete) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .formFactor(formFactor)
                .tamanioGabinete(tamanioGabinete)
                .build();
    }
}

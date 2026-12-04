package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosMiniPc(
        Gama gama,
        String marcaChip,
        int nivel,
        int capacidadGb) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .gama(gama)
                .marcaChip(marcaChip)
                .nivel(nivel)
                .capacidadGb(capacidadGb)
                .build();
    }
}

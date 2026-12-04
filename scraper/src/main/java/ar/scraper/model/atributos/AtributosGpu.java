package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosGpu(
        String marcaChip,
        Gama gama,
        int generacion,
        int capacidadGb,
        int nivel,
        String modelo,
        int rendimiento) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .marcaChip(marcaChip)
                .gama(gama)
                .generacion(generacion)
                .capacidadGb(capacidadGb)
                .nivel(nivel)
                .modelo(modelo)
                .rendimiento(rendimiento)
                .build();
    }
}

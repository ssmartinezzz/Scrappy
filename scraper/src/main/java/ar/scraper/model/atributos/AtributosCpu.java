package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosCpu(
        String socket,
        Gama gama,
        int generacion,
        String marcaChip,
        int nivel,
        String modelo,
        int rendimiento,
        int rendimientoGaming) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .socket(socket)
                .gama(gama)
                .generacion(generacion)
                .marcaChip(marcaChip)
                .nivel(nivel)
                .modelo(modelo)
                .rendimiento(rendimiento)
                .rendimientoGaming(rendimientoGaming)
                .build();
    }
}

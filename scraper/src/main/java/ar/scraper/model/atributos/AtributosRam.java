package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosRam(
        String ddr,
        int capacidadGb,
        String tipoMemoria,
        int velocidadMhz,
        int modulos,
        int latenciaCl) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .ddr(ddr)
                .capacidadGb(capacidadGb)
                .tipoMemoria(tipoMemoria)
                .velocidadMhz(velocidadMhz)
                .modulos(modulos)
                .latenciaCl(latenciaCl)
                .build();
    }
}

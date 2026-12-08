package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record AtributosMotherboard(
        String socket,
        String ddr,
        String formFactor,
        String marcaChip,
        int tierChipset,
        boolean wifi,
        int anioChipset) implements AtributosTecnologia {

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .socket(socket)
                .ddr(ddr)
                .formFactor(formFactor)
                .marcaChip(marcaChip)
                .tierChipset(tierChipset)
                .wifi(wifi)
                .anioChipset(anioChipset)
                .build();
    }
}

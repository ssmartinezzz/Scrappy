package ar.scraper.pcs;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

public record PcPick(
        String slot, String sitio, String nombre, double precio,
        String url, String img, String marca, TechSpecs specs) {
}

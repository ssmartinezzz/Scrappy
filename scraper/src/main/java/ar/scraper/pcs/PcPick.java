package ar.scraper.pcs;

public record PcPick(
        String slot, String sitio, String nombre, double precio,
        String url, String img, String marca, TechSpecs specs) {
}

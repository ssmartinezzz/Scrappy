package ar.scraper.pcs.capacidad;

import ar.scraper.pcs.TechSpecs;

import java.util.List;
import java.util.Optional;

/**
 * The buckets of one category (the third level of /picks, under the sub-category) over ONE numeric spec: capacity in GB by
 * default, watts for a power supply. One implementation per category; the filter and the counts only see this interface, so a
 * new category, or a new spec, is one new class.
 */
public interface NivelCapacidad {

    /** A bucket: {@code slug} is the URL segment, {@code label} what the chip says. */
    record Cubeta(String slug, String label) {}

    /** The {@code Product.categoria} this level applies to. */
    String categoria();

    /** Every bucket, smallest first. */
    List<Cubeta> cubetas();

    /** The spec this level buckets, read off the parsed name; 0 is an abstention. Capacity in GB unless a level says otherwise. */
    default int valor(TechSpecs specs) {
        return specs.capacidadGb();
    }

    /** What the chip row is called ("Capacidad", "Potencia"). */
    default String titulo() {
        return "Capacidad";
    }

    /** The bucket holding {@code valor}; empty for an abstention ({@code valor <= 0}) or a value outside every bucket. */
    Optional<Cubeta> cubetaDe(int valor);
}

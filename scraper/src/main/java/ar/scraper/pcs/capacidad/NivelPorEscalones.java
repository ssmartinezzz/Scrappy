package ar.scraper.pcs.capacidad;

import java.util.List;
import java.util.Optional;

/** A level made of closed {@code [min, max]} ranges of its spec ({@link #valor}); subclasses only declare the ranges. */
abstract class NivelPorEscalones implements NivelCapacidad {

    record Escalon(Cubeta cubeta, int min, int max) {
        boolean contiene(int valor) {
            return valor >= min && valor <= max;
        }
    }

    static Escalon escalon(String slug, String label, int min, int max) {
        return new Escalon(new Cubeta(slug, label), min, max);
    }

    abstract List<Escalon> escalones();

    @Override
    public List<Cubeta> cubetas() {
        return escalones().stream().map(Escalon::cubeta).toList();
    }

    @Override
    public Optional<Cubeta> cubetaDe(int valor) {
        if (valor <= 0) return Optional.empty();
        return escalones().stream().filter(e -> e.contiene(valor)).map(Escalon::cubeta).findFirst();
    }
}

package ar.scraper.outfits;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class EscalaDeRasgos {

    private static final String ESCALON = ">=";

    public record Tramo(String slug, double desde, double hasta) {
        boolean contiene(double valor) {
            return valor >= desde && valor < hasta;
        }
    }

    private final String atributo;
    private final boolean escalera;
    private final List<Tramo> tramos;

    private EscalaDeRasgos(String atributo, boolean escalera, List<Tramo> tramos) {
        validar(atributo, tramos);
        this.atributo = atributo;
        this.escalera = escalera;
        this.tramos = List.copyOf(tramos);
    }

    public static EscalaDeRasgos escalera(String atributo, Tramo... tramos) {
        return new EscalaDeRasgos(atributo, true, List.of(tramos));
    }

    public static EscalaDeRasgos cubetas(String atributo, Tramo... tramos) {
        return new EscalaDeRasgos(atributo, false, List.of(tramos));
    }

    public static Tramo tramo(String slug, double desde, double hasta) {
        return new Tramo(slug, desde, hasta);
    }

    public static Tramo hasta(String slug, double hasta) {
        return new Tramo(slug, 0.0, hasta);
    }

    public static Tramo desde(String slug, double desde) {
        return new Tramo(slug, desde, Double.POSITIVE_INFINITY);
    }

    public String atributo() {
        return atributo;
    }

    public boolean esEscalera() {
        return escalera;
    }

    public List<Tramo> tramos() {
        return tramos;
    }

    public Optional<Tramo> de(double valor) {
        if (!(valor > 0.0)) return Optional.empty();
        return tramos.stream().filter(t -> t.contiene(valor)).findFirst();
    }

    public void agregar(String categoria, double valor, Consumer<String> rasgos) {
        Optional<Tramo> propio = de(valor);
        if (propio.isEmpty()) return;
        String base = RasgosTipados.PREFIJO + categoria + ":" + atributo + ":";
        rasgos.accept(base + propio.get().slug());
        if (!escalera) return;
        for (Tramo t : tramos) {
            rasgos.accept(base + ESCALON + t.slug());
            if (t.slug().equals(propio.get().slug())) return;
        }
    }

    private static void validar(String atributo, List<Tramo> tramos) {
        if (atributo == null || atributo.isBlank() || tramos.isEmpty()) {
            throw new IllegalArgumentException("escala sin atributo o sin tramos");
        }
        double esperado = 0.0;
        for (Tramo t : tramos) {
            if (t.desde() != esperado || !(t.hasta() > t.desde())) {
                throw new IllegalArgumentException("tramos no contiguos en " + atributo + ": " + t.slug());
            }
            esperado = t.hasta();
        }
        if (esperado != Double.POSITIVE_INFINITY) {
            throw new IllegalArgumentException("el ultimo tramo de " + atributo + " debe ser abierto");
        }
    }
}

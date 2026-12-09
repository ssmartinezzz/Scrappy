package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoriasPartidas;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;

public final class CorteDeCategoria {

    public record Resultado(String categoria, String subCategoria) {
    }

    private record Regla(String origen, String destino, BiPredicate<String, String> aplica, boolean conservaSub) {
    }

    private static final Pattern MENCIONA_TV = Pattern.compile(
        "(?<![a-z0-9])(?:tvs?|televisor(?:es)?|television|televisores)(?![a-z0-9])");

    private static final Set<String> SUBS_DE_INSUMO = Set.of("tinta", "toner", "filamento");

    private static final List<Regla> REGLAS = List.of(
        new Regla("Celular", CategoriasPartidas.ACCESORIO_DE_CELULAR, (sub, nombre) -> !"Smartphone".equals(sub), true),
        new Regla("Impresión", CategoriasPartidas.INSUMO_DE_IMPRESION, (sub, nombre) -> SUBS_DE_INSUMO.contains(sub), true),
        new Regla("Reloj", CategoriasPartidas.CORREA_DE_RELOJ, (sub, nombre) -> RelojReglas.MALLA.equals(sub), false),
        new Regla("Cooler", CategoriasPartidas.PASTA_TERMICA, (sub, nombre) -> "pasta".equals(sub), false),
        new Regla("Pequeño Electrodoméstico", CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO,
            (sub, nombre) -> "Accesorio y Repuesto".equals(sub), false),
        new Regla("TV y Audio", CategoriasPartidas.SOPORTE_TV, (sub, nombre) -> "Soporte".equals(sub) && mencionaTv(nombre), false));

    private CorteDeCategoria() {
    }

    public static Resultado aplicar(String categoria, String subCategoria, String nombre) {
        String sub = subCategoria == null ? "" : subCategoria;
        for (Regla regla : REGLAS) {
            if (regla.origen().equals(categoria) && regla.aplica().test(sub, nombre == null ? "" : nombre)) {
                return new Resultado(regla.destino(), regla.conservaSub() ? sub : "");
            }
        }
        return new Resultado(categoria, sub);
    }

    private static boolean mencionaTv(String nombre) {
        return MENCIONA_TV.matcher(AccentStripper.strip(nombre.toLowerCase())).find();
    }
}

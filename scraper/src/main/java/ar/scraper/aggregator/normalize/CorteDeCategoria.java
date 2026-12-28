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

    private static final Pattern RANGO_DE_PULGADAS = Pattern.compile("[0-9]{2} ?(?:\"|''|”)? (?:a|-) [4-9][0-9] ?(?:\"|''|”|pulgadas)");

    private static final Set<String> SUBS_DE_INSUMO = Set.of("tinta", "toner", "filamento");

    static final Set<String> SUBS_DE_COCINA = Set.of(
        "Cocina Modular", "Alacena", "Bajo Mesada", "Despensero", "Mesada", "Portahorno");

    private static final String MUEBLE = "Mueble";

    private static final List<Regla> REGLAS = List.of(
        new Regla("Bazar", ObjetosPropiosReglas.MATE, (sub, nombre) -> "Mate y Accesorios".equals(sub) && !esSorbete(nombre), false),
        new Regla("Celular", CategoriasPartidas.ACCESORIO_DE_CELULAR, (sub, nombre) -> !"Smartphone".equals(sub), true),
        new Regla("Impresión", CategoriasPartidas.INSUMO_DE_IMPRESION, (sub, nombre) -> SUBS_DE_INSUMO.contains(sub), true),
        new Regla("Reloj", CategoriasPartidas.CORREA_DE_RELOJ, (sub, nombre) -> RelojReglas.MALLA.equals(sub), false),
        new Regla("Cooler", CategoriasPartidas.PASTA_TERMICA, (sub, nombre) -> "pasta".equals(sub), false),
        new Regla("Pequeño Electrodoméstico", CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO,
            (sub, nombre) -> "Accesorio y Repuesto".equals(sub), false),
        new Regla("TV y Audio", CategoriasPartidas.SOPORTE_TV, (sub, nombre) -> "Soporte".equals(sub) && (mencionaTv(nombre) || RANGO_DE_PULGADAS.matcher(nombre).find()), false),
        new Regla(MUEBLE, CategoriasPartidas.MUEBLE_DE_COCINA, (sub, nombre) -> SUBS_DE_COCINA.contains(sub), true),
        porSub(CategoriasPartidas.RACK_DE_TV, Set.of("Rack de TV")),
        porSub(CategoriasPartidas.MESA_DE_LUZ, Set.of("Mesa de Luz")),
        porSub(CategoriasPartidas.COMODA_Y_CHIFONIER, Set.of("Cómoda y Cajonera", "Chifonier")),
        porSub(CategoriasPartidas.BIBLIOTECA, Set.of("Biblioteca")),
        porSub(CategoriasPartidas.VAJILLERO_Y_APARADOR, Set.of("Vajillero", "Aparador")),
        porSub(CategoriasPartidas.ZAPATERO, Set.of("Zapatero")));

    private static Regla porSub(String destino, Set<String> subs) {
        return new Regla(MUEBLE, destino, (sub, nombre) -> subs.contains(sub), false);
    }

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

    private static boolean esSorbete(String nombre) {
        return nombre.toLowerCase().contains("sorbete");
    }

    private static boolean mencionaTv(String nombre) {
        return MENCIONA_TV.matcher(AccentStripper.strip(nombre.toLowerCase())).find();
    }
}

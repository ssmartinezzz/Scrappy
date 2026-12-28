package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.classification.CategoryGroups;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AmbienteDeMuebles {

    private static final String MESA = "Mesa";
    private static final String SILLA = "Silla";
    private static final String SILLON = "Sillón";
    private static final String MUEBLE_DE_EXTERIOR = "Mueble de Exterior";
    private static final String CAJA_DE_HERRAMIENTAS = "Caja de Herramientas";
    private static final String ESCALERA = "Escalera";

    private static final String BANQUETA = "Banqueta y Taburete";
    private static final String SUB_COMEDOR = "Comedor";
    private static final String SUB_LIVING = "Living";
    private static final String SUB_BISTRO = "Bistró";
    private static final String SILLA_COMEDOR = "comedor";
    private static final String SILLA_INFANTIL = "infantil";

    private static final String SUB_APLIQUE = "Aplique";
    private static final Set<String> CATEGORIAS = Set.of(MESA, SILLA, SILLON, MUEBLE_DE_EXTERIOR, CategoriasPartidas.JUEGO_DE_JARDIN);
    private static final Set<String> SUBS_DE_ESCRITORIO = Set.of("gamer", "oficina");
    private static final Set<String> SUBS_DE_AFUERA = Set.of("exterior", "Sillón de Exterior", "Mesa Plegable y de Exterior");
    private static final Set<String> RAICES_CON_SENAL = Set.of("jardin", "exterior");

    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern RUTA_DE_AFUERA = Pattern.compile("camping|\\b(?:exterior|outdoor|jardin|patio|playa)\\b");
    private static final Pattern RUTA_DE_ADENTRO = Pattern.compile(
            "\\b(?:muebles|comedor|living|cocina|oficina|interior|dormitorio|banos?|bebes?|escritorio|deco|decoracion|organizacion)\\b");
    private static final Pattern NOMBRE_DE_AFUERA = Pattern.compile(
            "\\b(?:exterior(?:es)?|outdoors?|jardin(?:es)?|camping|playa|player[oa]s?|patio)\\b");
    private static final Pattern NOMBRE_DEBIL = Pattern.compile(
            "\\b(?:rattan|ratan|plegables?|textileno|director|reposera|hamaca|columpio|waterdog|coleman)\\b");
    private static final Pattern DICE_INTERIOR = Pattern.compile("\\binterior(?:es)?\\b");
    private static final Pattern BANCO_DE_TRABAJO = Pattern.compile("\\bbancos? (?:de )?trabajo\\b");
    private static final Pattern BANCO_ESCALERA = Pattern.compile("\\bbancos? escaleras?\\b");
    private static final Pattern ACCESORIO = Pattern.compile("^(?:funda|cobertor|cubre|protector|almohadon|frapera|tapa)");
    private static final Pattern PIEZA = Pattern.compile(
            "\\b(?:(?<banqueta>banquetas?|taburetes?|banquitos?|stool)|(?<silla>sillas?|sillitas?|mecedoras?)"
                    + "|(?<sillon>sillon(?:es)?|sofas?|puffs?|poufs?|futon(?:es)?|butacas?|sitial(?:es)?)"
                    + "|(?<mesa>mesas?|mesitas?|minimesas?|desayunador(?:es)?)|(?<banco>banc[oa]s?))\\b");
    private static final Pattern JUEGO_NOMBRADO = Pattern.compile(
            "\\b(?:juego|set|combo|conjunto)(?: de)? (?:jardin|exterior|living|comedor|bistro|muebles|conversacion|terraza|balcon)\\b"
                    + "|^(?:comedor|living)\\b|\\bbistro set\\b"
                    + "|^(?:set|juego) (?!(?:de )?bar\\b)(?:[a-z]+ ){1,3}[0-9]+ (?:personas|cuerpos)\\b");
    private static final Pattern ENCABEZA_JUEGO = Pattern.compile("^(?:juego|set|combo|conjunto|kit)\\b");
    private static final Pattern ASIENTO = Pattern.compile("\\b(?:sillas?|sillon(?:es)?|banc[oa]s?|banquetas?|taburetes?|sofas?|butacas?)\\b");
    private static final Pattern ASIENTOS_CONTADOS = Pattern.compile(
            "(?<!para )(?<!sin )\\b(?:[2-9]|1[0-2]|con) (?:sillas?|banquetas?|taburetes?|bancas?)\\b");
    private static final Pattern MESA_QUE_NO_ES_DE_COMER = Pattern.compile("\\b(?:infantil|ratona|luz|noche|escritorio)\\b");
    private static final Pattern APLIQUE = Pattern.compile("\\b(?:apliques?|difusor(?:es)?)\\b");
    private static final Pattern DE_BISTRO = Pattern.compile("\\bbistro\\b");
    private static final Pattern DE_LIVING = Pattern.compile("\\b(?:living|sillon(?:es)?|sofas?|puffs?|ratona|conversacion|esquinero|cuerpos)\\b");
    private static final Pattern DE_COMEDOR = Pattern.compile("\\b(?:comedor|sillas?|banc[oa]s?|banquetas?|taburetes?)\\b");

    private enum Pieza { BANQUETA, SILLA, SILLON, MESA, BANCO, NINGUNA }

    private record Ruta(boolean afuera, boolean adentro) {
    }

    private AmbienteDeMuebles() {
    }

    static Set<String> subs(String categoria) {
        if (CategoriasPartidas.ILUMINACION_DE_EXTERIOR.equals(categoria)) return Set.of(SUB_APLIQUE);
        if (SILLA.equals(categoria)) return Set.of(BANQUETA);
        if (CategoriasPartidas.JUEGO_DE_JARDIN.equals(categoria)) return Set.of(SUB_COMEDOR, SUB_LIVING, SUB_BISTRO);
        return Set.of();
    }

    public static CorteDeCategoria.Resultado aplicar(String categoria, String subCategoria, String nombre, String ruta) {
        String sub = subCategoria == null ? "" : subCategoria;
        CorteDeCategoria.Resultado igual = new CorteDeCategoria.Resultado(categoria, sub);
        if (CategoriasPartidas.LAMPARA_Y_APLIQUE.equals(categoria)) {
            String texto = limpiar(nombre);
            if (!afueraPorRutaONombre(leer(ruta), texto)) return igual;
            return corte(CategoriasPartidas.ILUMINACION_DE_EXTERIOR, esAplique(sub, texto) ? SUB_APLIQUE : "");
        }
        if (categoria == null || !CATEGORIAS.contains(categoria)) return igual;
        String texto = limpiar(nombre);
        if (ACCESORIO.matcher(texto).find()) return igual;
        if (BANCO_DE_TRABAJO.matcher(texto).find()) return corte(CAJA_DE_HERRAMIENTAS, "");
        if (BANCO_ESCALERA.matcher(texto).find()) return corte(ESCALERA, "");
        Pieza pieza = piezaDe(texto);
        if (pieza != Pieza.BANQUETA && SILLA.equals(categoria) && SUBS_DE_ESCRITORIO.contains(sub)) return igual;
        Ruta recorrido = leer(ruta);
        if (afuera(recorrido, texto, sub)) return deAfuera(categoria, texto, pieza);
        return deAdentro(categoria, sub, texto, pieza, recorrido);
    }

    private static boolean afuera(Ruta ruta, String texto, String sub) {
        if (afueraPorRutaONombre(ruta, texto)) return true;
        if (NOMBRE_DE_AFUERA.matcher(texto).find()) return false;
        if (ruta.adentro() || SILLA_INFANTIL.equals(sub)) return false;
        return SUBS_DE_AFUERA.contains(sub) || NOMBRE_DEBIL.matcher(texto).find();
    }

    private static boolean esAplique(String sub, String texto) {
        return SUB_APLIQUE.equals(sub) || APLIQUE.matcher(texto).find();
    }

    private static boolean afueraPorRutaONombre(Ruta ruta, String texto) {
        if (ruta.afuera()) return true;
        return NOMBRE_DE_AFUERA.matcher(texto).find() && !(ruta.adentro() && DICE_INTERIOR.matcher(texto).find());
    }

    private static CorteDeCategoria.Resultado deAfuera(String categoria, String texto, Pieza pieza) {
        if (CategoriasPartidas.JUEGO_DE_JARDIN.equals(categoria) || esJuego(texto, pieza)) {
            return corte(CategoriasPartidas.JUEGO_DE_JARDIN, ambienteDelJuego(texto));
        }
        String destino = switch (pieza) {
            case BANQUETA, SILLA -> CategoriasPartidas.SILLA_DE_EXTERIOR;
            case SILLON -> CategoriasPartidas.SILLON_DE_EXTERIOR;
            case MESA -> CategoriasPartidas.MESA_DE_EXTERIOR;
            case BANCO -> MUEBLE_DE_EXTERIOR;
            case NINGUNA -> destinoPorOrigen(categoria);
        };
        return corte(destino, "");
    }

    private static String destinoPorOrigen(String categoria) {
        return switch (categoria) {
            case MESA -> CategoriasPartidas.MESA_DE_EXTERIOR;
            case SILLA -> CategoriasPartidas.SILLA_DE_EXTERIOR;
            case SILLON -> CategoriasPartidas.SILLON_DE_EXTERIOR;
            default -> categoria;
        };
    }

    private static CorteDeCategoria.Resultado deAdentro(String categoria, String sub, String texto, Pieza pieza, Ruta ruta) {
        return switch (categoria) {
            case MESA -> mesaDeAdentro(sub, texto);
            case SILLA -> sillaDeAdentro(sub, pieza);
            case SILLON -> sillonDeAdentro(sub, pieza);
            case MUEBLE_DE_EXTERIOR -> muebleDeAdentro(texto, pieza, ruta);
            default -> corte(categoria, sub);
        };
    }

    private static CorteDeCategoria.Resultado mesaDeAdentro(String sub, String texto) {
        if (CategoriasPartidas.JUEGO_DE_COMEDOR.equals(sub) || cuentaAsientos(texto)) {
            return corte(CategoriasPartidas.JUEGO_DE_COMEDOR, "");
        }
        return corte(MESA, SUBS_DE_AFUERA.contains(sub) ? "" : sub);
    }

    private static boolean cuentaAsientos(String texto) {
        return ASIENTOS_CONTADOS.matcher(texto).find() && !MESA_QUE_NO_ES_DE_COMER.matcher(texto).find();
    }

    private static CorteDeCategoria.Resultado sillaDeAdentro(String sub, Pieza pieza) {
        if (pieza == Pieza.BANQUETA && !SILLA_INFANTIL.equals(sub)) return corte(SILLA, BANQUETA);
        return corte(SILLA, SUBS_DE_AFUERA.contains(sub) ? SILLA_COMEDOR : sub);
    }

    private static CorteDeCategoria.Resultado sillonDeAdentro(String sub, Pieza pieza) {
        if (pieza == Pieza.BANQUETA && sub.isEmpty()) return corte(SILLA, BANQUETA);
        return corte(SILLON, SUBS_DE_AFUERA.contains(sub) ? "" : sub);
    }

    private static CorteDeCategoria.Resultado muebleDeAdentro(String texto, Pieza pieza, Ruta ruta) {
        if (esJuego(texto, pieza)) {
            return SUB_LIVING.equals(ambienteDelJuego(texto))
                    ? corte(SILLON, "Sofá")
                    : corte(CategoriasPartidas.JUEGO_DE_COMEDOR, "");
        }
        return switch (pieza) {
            case BANQUETA -> corte(SILLA, BANQUETA);
            case SILLA -> corte(SILLA, SILLA_COMEDOR);
            case SILLON -> corte(SILLON, "");
            case MESA -> corte(MESA, "");
            case BANCO -> ruta.adentro() ? corte(SILLA, BANQUETA) : corte(MUEBLE_DE_EXTERIOR, "");
            case NINGUNA -> corte(MUEBLE_DE_EXTERIOR, "");
        };
    }

    private static CorteDeCategoria.Resultado corte(String categoria, String sub) {
        return new CorteDeCategoria.Resultado(categoria, sub);
    }

    private static Pieza piezaDe(String texto) {
        Matcher m = PIEZA.matcher(texto);
        if (!m.find()) return Pieza.NINGUNA;
        return Arrays.stream(Pieza.values())
                .filter(p -> p != Pieza.NINGUNA && m.group(p.name().toLowerCase()) != null)
                .findFirst()
                .orElse(Pieza.NINGUNA);
    }

    private static boolean esJuego(String texto, Pieza primera) {
        if (JUEGO_NOMBRADO.matcher(texto).find()) return true;
        boolean encabeza = primera == Pieza.MESA || ENCABEZA_JUEGO.matcher(texto).find();
        return encabeza && PIEZA.matcher(texto).results().anyMatch(r -> r.group().startsWith("mesa"))
                && ASIENTO.matcher(texto).find();
    }

    private static String ambienteDelJuego(String texto) {
        if (DE_BISTRO.matcher(texto).find()) return SUB_BISTRO;
        if (DE_LIVING.matcher(texto).find()) return SUB_LIVING;
        return DE_COMEDOR.matcher(texto).find() ? SUB_COMEDOR : "";
    }

    static boolean esRutaDeAfuera(String ruta) {
        return leer(ruta).afuera();
    }

    private static Ruta leer(String ruta) {
        if (ruta == null) return new Ruta(false, false);
        if (CategoriasPartidas.esDeExterior(ruta)) return new Ruta(true, false);
        if (CategoryGroups.canonicalCategories().contains(ruta)) return new Ruta(false, false);
        List<String> niveles = Arrays.stream(ruta.split(">")).map(AmbienteDeMuebles::limpiar).toList();
        List<String> utiles = niveles.stream()
                .skip(niveles.size() > 1 && !RAICES_CON_SENAL.contains(niveles.get(0)) ? 1 : 0)
                .filter(nivel -> !nivel.contains("hogar"))
                .toList();
        boolean afuera = utiles.stream().anyMatch(nivel -> RUTA_DE_AFUERA.matcher(nivel).find());
        return new Ruta(afuera, !afuera && utiles.stream().anyMatch(nivel -> RUTA_DE_ADENTRO.matcher(nivel).find()));
    }

    private static String limpiar(String texto) {
        if (texto == null) return "";
        return NO_ALNUM.matcher(AccentStripper.strip(texto.toLowerCase())).replaceAll(" ").trim();
    }
}

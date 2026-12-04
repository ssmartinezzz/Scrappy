package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.AtributosSuplemento;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class TaxonomiaDeSuplementos {

    private TaxonomiaDeSuplementos() {
    }

    private static final Pattern NO_ALFANUMERICO = Pattern.compile("[^a-z0-9]+");

    public record SubtipoSuplemento(String tipo, String grupo, boolean comida, String[] keywords) {
        SubtipoSuplemento(String tipo, String[] keywords) { this(tipo, null, false, keywords); }
        SubtipoSuplemento(String tipo, String grupo, String[] keywords) { this(tipo, grupo, false, keywords); }

        static SubtipoSuplemento comida(String tipo, String grupo, String[] keywords) {
            return new SubtipoSuplemento(tipo, grupo, true, keywords);
        }
    }

    public static final List<SubtipoSuplemento> SUPLEMENTO_SUBTIPOS = List.of(
            new SubtipoSuplemento("Proteína en Polvo", "Proteína", new String[]{
                    "proteina", "protein", "whey", "isolate", "concentrate",
                    "caseina", "casein", "proteina isolada", "proteina hidrolizada"
            }),
            new SubtipoSuplemento("Barra Proteica", "Proteína", new String[]{
                    "barra proteica", "barra protein", "barra de proteina", "bar proteica",
                    "barra energetica", "barrita proteica", "barrita protein", "barrita"
            }),
            new SubtipoSuplemento("Pancake / Waffle", "Proteína", new String[]{
                    "pancake", "panqueque", "waffle", "hotcake proteico",
                    "preparo pancake", "mezcla pancake", "mix pancake"
            }),
            new SubtipoSuplemento("Snack Proteico", "Proteína", new String[]{
                    "snack proteico", "snack proteica",
                    "cookie proteica", "cookie protein",
                    "budín proteico", "budin proteico",
                    "muffin proteico", "brownie proteico", "alfajor proteico",
                    "tortita proteica", "galleta proteica",
                    "cupcake", "pudding", "budin", "budín", "omelette", "omelet"
            }),
            new SubtipoSuplemento("Creatina", new String[]{"creatina", "creatine", "monohidrato"}),
            new SubtipoSuplemento("BCAA", GarmentTaxonomy.KW_BCAA_SUP),
            new SubtipoSuplemento("Pre-Workout", GarmentTaxonomy.KW_PRE_WORKOUT_SUP),
            new SubtipoSuplemento("Gainer", new String[]{
                    "gainer", "hipercalorico", "ganador de peso", "mass gainer"
            }),
            new SubtipoSuplemento("Colágeno", GarmentTaxonomy.KW_COLAGENO),
            new SubtipoSuplemento("Quemador", new String[]{"quemador", "fat burner", "termogenico", "carnitina", "cla "}),
            new SubtipoSuplemento("Vitamina C", "Vitaminas", new String[]{
                    "vitamina c", "vitamin c", "acido ascorbico", "ascórbico", "ascorbico"
            }),
            new SubtipoSuplemento("Multivitamínico", "Vitaminas", new String[]{
                    "multivitaminico", "multivitamin", "polivitaminico", "complejo vitaminico",
                    "complejo vitamínico", "multivit"
            }),
            new SubtipoSuplemento("Vitamina D", "Vitaminas", new String[]{
                    "vitamina d", "vitamin d", "colecalciferol", "vitamina d3", "vit d"
            }),
            new SubtipoSuplemento("Omega 3", "Vitaminas", new String[]{
                    "omega 3", "omega3", "omega-3", "aceite de pescado", "fish oil", "dha", "epa"
            }),
            new SubtipoSuplemento("Complejo B", "Vitaminas", new String[]{
                    "complejo b", "vitamina b", "vitaminas b", "b12", "b6", "b complex",
                    "cianocobalamina", "metilcobalamina"
            }),
            new SubtipoSuplemento("Zinc", "Vitaminas", new String[]{
                    "zinc", "gluconato de zinc", "picolinato de zinc", "citrato de zinc"
            }),
            new SubtipoSuplemento("Magnesio", new String[]{"magnesio", "magnesium", "citrato de magnesio"}),
            new SubtipoSuplemento("Mayonesa", "Aderezos", new String[]{
                    "mayonesa fit", "mayonesa light", "mayonesa proteica", "mayonesa zero",
                    "mayo fit", "mayo proteica", "mayo light",
                    "mayonesa"
            }),
            new SubtipoSuplemento("Ketchup / Salsa", "Aderezos", new String[]{
                    "ketchup", "ketchup fit", "ketchup zero", "ketchup sin azucar",
                    "salsa fit", "salsa zero", "salsa de tomate fit",
                    "topping proteico", "topping fit",
                    "aderezo fit", "aderezo proteico"
            }),
            new SubtipoSuplemento("Mostaza", "Aderezos", new String[]{
                    "mostaza fit", "mostaza light", "mostaza zero", "mostaza dijón",
                    "mostaza dijon", "mostaza americana", "mostaza de grano",
                    "salsa mostaza"
            }),
            new SubtipoSuplemento("Maple / Sirope", "Aderezos", new String[]{
                    "maple", "maple fit", "maple sin azucar", "maple zero",
                    "jarabe de arce", "sirope", "sirope fit", "sirope zero",
                    "sirope sin azucar"
            }),
            SubtipoSuplemento.comida("Mermelada / Dulce", "Aderezos", new String[]{
                    "mermelada", "jalea", "dulce de leche", "dulce de membrillo",
                    "untable", "crema untable"
            }),
            SubtipoSuplemento.comida("Miel / Endulzante", "Aderezos", new String[]{
                    "miel ", "endulzante", "edulcorante", "stevia", "sucralosa",
                    "eritritol", "monk fruit"
            }),
            SubtipoSuplemento.comida("Postre Proteico", "Proteína", new String[]{
                    "postre proteico", "flan proteico", "helado proteico",
                    "mousse proteico", "gelatina proteica",
                    "yogur proteico", "yoghurt proteico", "yogur con proteina"
            }),
            SubtipoSuplemento.comida("Bebida Proteica", "Bebidas", new String[]{
                    "bebida proteica", "agua proteica",
                    "leche proteica", "leche con proteina", "leche alta en proteina",
                    "listo para tomar", "listo para beber", "ready to drink",
                    "bebida deportiva", "isotonica"
            }),
            SubtipoSuplemento.comida("Infusiones", "Bebidas", new String[]{
                    "yerba", "mate ", "te verde", "matcha", "infusion",
                    "cafe molido", "cafe en grano", "cafe instantaneo"
            }),
            SubtipoSuplemento.comida("Pasta de Maní", "Alimentos", new String[]{
                    "pasta de mani", "manteca de mani", "mantequilla de mani",
                    "crema de mani", "pasta de almendra", "manteca de almendra",
                    "mantequilla de almendra"
            }),
            SubtipoSuplemento.comida("Avena / Harina", "Alimentos", new String[]{
                    "avena", "harina de avena", "harina integral", "harina de almendra",
                    "oatmeal", "porridge"
            }),
            SubtipoSuplemento.comida("Granola / Cereal", "Alimentos", new String[]{
                    "granola", "cereal", "muesli", "copos de"
            }),
            SubtipoSuplemento.comida("Galletas / Tostadas", "Alimentos", new String[]{
                    "galletita", "galleta", "tostada", "rice cake",
                    "pan proteico", "pan integral", "tortita de arroz"
            }),
            SubtipoSuplemento.comida("Fideos / Arroz", "Alimentos", new String[]{
                    "fideos", "arroz", "konjac", "noodles"
            }),
            SubtipoSuplemento.comida("Snack Salado", "Alimentos", new String[]{
                    "palmito", "chips", "snack saludable", "tostaditas",
                    "pochoclo", "popcorn"
            }),
            SubtipoSuplemento.comida("Frutos Secos", "Alimentos", new String[]{
                    "frutos secos", "almendra", "nueces", "nuez ", "castanas",
                    "castaña de caju", "pistacho", "mani ", "semillas", "chia "
            })
    );

    public static final Set<String> TIPOS_COMBO_OUTFIT = SUPLEMENTO_SUBTIPOS.stream()
            .filter(s -> !s.comida())
            .map(SubtipoSuplemento::tipo)
            .collect(Collectors.toCollection(LinkedHashSet::new));

    private static final List<String> PRECEDENCIA_CLASIFICACION = List.of(
            "Barra Proteica", "Pancake / Waffle", "Snack Proteico",
            "Creatina", "Pre-Workout", "BCAA", "Gainer", "Quemador",
            "Multivitamínico", "Vitamina C", "Vitamina D", "Complejo B",
            "Omega 3", "Zinc", "Magnesio",
            "Mayonesa", "Ketchup / Salsa", "Mostaza", "Maple / Sirope",
            "Mermelada / Dulce", "Miel / Endulzante",
            "Postre Proteico", "Bebida Proteica", "Infusiones",
            "Pasta de Maní", "Avena / Harina", "Granola / Cereal",
            "Galletas / Tostadas", "Fideos / Arroz", "Snack Salado", "Frutos Secos",
            "Proteína en Polvo", "Colágeno");

    private static final String[] FORMATO_NO_POLVO = {
            "leche proteica", "leche con proteina", "leche saborizada",
            "yogur proteico", "yogur con proteina", "yoghurt proteico",
            "helado proteico", "flan proteico", "postre proteico",
            "pan proteico", "galletita proteica",
            "bebida proteica", "agua proteica",
            "listo para tomar", "listo para beber", "listo para consumir",
            "ready to drink",
    };

    private static final String[] FORMATO_ALIMENTO = {
            "leche", "yogur", "yoghurt", "helado", "flan", "postre", "mousse", "gelatina",
            "pan", "galletita", "galleta", "budin", "muffin", "alfajor", "tortita",
            "avena", "granola", "cereal", "queso", "chips", "snack",
            "agua", "jugo", "cafe", "bebida", "crema", "mantequilla", "fideos", "pasta",
            "waffle", "pancake", "panqueque", "brownie", "cookie", "cupcake", "pudding",
    };

    private static final String[] CABEZA_PROTEINA = {
            "proteina", "protein", "whey", "isolate", "caseina", "casein"
    };

    private static boolean esProteinaAgregadaAUnAlimento(String nombreNormalizado) {
        int proteina = primeraAparicion(nombreNormalizado, CABEZA_PROTEINA);
        if (proteina < 0) return false;
        int alimento = primeraAparicion(nombreNormalizado, FORMATO_ALIMENTO);
        return alimento >= 0 && alimento < proteina;
    }

    private static boolean esElSaborDeUnPolvo(String nombreNormalizado) {
        int proteina = primeraAparicion(nombreNormalizado, CABEZA_PROTEINA);
        if (proteina < 0) return false;
        int alimento = primeraAparicion(nombreNormalizado, FORMATO_ALIMENTO);
        return alimento < 0 || alimento > proteina;
    }

    private static int primeraAparicion(String nombreNormalizado, String[] palabras) {
        int mejor = -1;
        for (String palabra : palabras) {
            int i = nombreNormalizado.indexOf(" " + palabra);
            if (i >= 0 && (mejor < 0 || i < mejor)) mejor = i;
        }
        return mejor;
    }

    private static final Map<String, Predicate<String>> VETO_POR_SUBTIPO = compilarVetos();

    private static Map<String, Predicate<String>> compilarVetos() {
        Map<String, Predicate<String>> vetos = new HashMap<>();
        vetos.put("Proteína en Polvo",
                vetoDeFrases(FORMATO_NO_POLVO).or(TaxonomiaDeSuplementos::esProteinaAgregadaAUnAlimento));
        for (SubtipoSuplemento subtipo : SUPLEMENTO_SUBTIPOS) {
            if (subtipo.comida()) vetos.put(subtipo.tipo(), TaxonomiaDeSuplementos::esElSaborDeUnPolvo);
        }
        return Map.copyOf(vetos);
    }

    private static final Predicate<String> SIN_VETO = n -> false;

    private static Predicate<String> vetoDeFrases(String[] frases) {
        List<String> compiladas = new ArrayList<>(frases.length);
        for (String frase : frases) {
            String norm = normalizar(frase);
            if (norm.isBlank()) continue;
            compiladas.add(norm.substring(0, norm.length() - 1));
        }
        List<String> finales = List.copyOf(compiladas);
        return nombre -> {
            for (String frase : finales) if (nombre.contains(frase)) return true;
            return false;
        };
    }

    private record SubtipoCompilado(String tipo, List<String> prefijos, List<String> exactos,
                                    Predicate<String> veto) {
        boolean matches(String nombreNormalizado) {
            if (veto.test(nombreNormalizado)) return false;
            for (String kw : prefijos) if (nombreNormalizado.contains(kw)) return true;
            for (String kw : exactos)  if (nombreNormalizado.contains(kw)) return true;
            return false;
        }
    }

    private static final List<SubtipoCompilado> SUBTIPOS_POR_PRECEDENCIA = compilarPorPrecedencia();

    private static List<SubtipoCompilado> compilarPorPrecedencia() {
        Map<String, SubtipoSuplemento> porTipo = new LinkedHashMap<>();
        for (SubtipoSuplemento s : SUPLEMENTO_SUBTIPOS) porTipo.put(s.tipo(), s);

        if (!porTipo.keySet().equals(new LinkedHashSet<>(PRECEDENCIA_CLASIFICACION))) {
            throw new IllegalStateException(
                    "PRECEDENCIA_CLASIFICACION y SUPLEMENTO_SUBTIPOS deben listar los mismos subtipos");
        }

        List<SubtipoCompilado> out = new ArrayList<>(PRECEDENCIA_CLASIFICACION.size());
        for (String tipo : PRECEDENCIA_CLASIFICACION) {
            List<String> prefijos = new ArrayList<>();
            List<String> exactos  = new ArrayList<>();
            for (String kw : porTipo.get(tipo).keywords()) {
                boolean palabraCompleta = kw.endsWith(" ");
                String norm = normalizar(kw);
                if (norm.isBlank()) continue;
                if (palabraCompleta) exactos.add(norm);
                else prefijos.add(norm.substring(0, norm.length() - 1));
            }
            out.add(new SubtipoCompilado(tipo, List.copyOf(prefijos), List.copyOf(exactos),
                    VETO_POR_SUBTIPO.getOrDefault(tipo, SIN_VETO)));
        }
        return List.copyOf(out);
    }

    public static String normalizar(String s) {
        String base = AccentStripper.strip(s.toLowerCase());
        return " " + NO_ALFANUMERICO.matcher(base).replaceAll(" ").trim() + " ";
    }

    private static final Map<String, String> SUBTIPO_POR_CATEGORIA = Map.ofEntries(
            Map.entry("Proteína",         "Proteína en Polvo"),
            Map.entry("Proteína Isolada", "Proteína en Polvo"),
            Map.entry("Proteína Vegetal", "Proteína en Polvo"),
            Map.entry("Barra Proteica",   "Barra Proteica"),
            Map.entry("Pancake Proteico", "Pancake / Waffle"),
            Map.entry("Snack Proteico",   "Snack Proteico"),
            Map.entry("Creatina",         "Creatina"),
            Map.entry("Pre-Workout",      "Pre-Workout"),
            Map.entry("BCAA",             "BCAA"),
            Map.entry("Gainer",           "Gainer"),
            Map.entry("Colágeno",         "Colágeno"),
            Map.entry("Magnesio",         "Magnesio"),
            Map.entry("Quemadores",       "Quemador"));

    public static final Set<String> CATEGORIAS_SUPLEMENTO = AtributosSuplemento.CATEGORIAS;

    static {
        Set<String> subtiposValidos = SUPLEMENTO_SUBTIPOS.stream()
                .map(SubtipoSuplemento::tipo).collect(Collectors.toSet());
        SUBTIPO_POR_CATEGORIA.forEach((categoria, tipo) -> {
            if (!CATEGORIAS_SUPLEMENTO.contains(categoria)) {
                throw new IllegalStateException(
                        "SUBTIPO_POR_CATEGORIA mapea una categoría ausente de CATEGORIAS_SUPLEMENTO: " + categoria);
            }
            if (!subtiposValidos.contains(tipo)) {
                throw new IllegalStateException(
                        "SUBTIPO_POR_CATEGORIA apunta a un subtipo inexistente: " + tipo);
            }
        });
    }

    public static String clasificar(String nombre, String categoria) {
        if (StringUtils.isBlank(nombre) || categoria == null || !CATEGORIAS_SUPLEMENTO.contains(categoria)) return "";
        String nombreNormalizado = normalizar(nombre);
        String tipo = porKeyword(nombreNormalizado);
        if (tipo == null) tipo = porCategoriaCanonica(categoria, nombreNormalizado);
        return tipo == null ? "" : tipo;
    }

    public static Set<String> subtipos() {
        return SUPLEMENTO_SUBTIPOS.stream().map(SubtipoSuplemento::tipo)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String porKeyword(String nombreNormalizado) {
        for (SubtipoCompilado subtipo : SUBTIPOS_POR_PRECEDENCIA) {
            if (subtipo.matches(nombreNormalizado)) return subtipo.tipo();
        }
        return null;
    }

    private static String porCategoriaCanonica(String categoria, String nombreNormalizado) {
        String tipo = SUBTIPO_POR_CATEGORIA.get(categoria);
        if (tipo == null) return null;
        Predicate<String> veto = VETO_POR_SUBTIPO.getOrDefault(tipo, SIN_VETO);
        return veto.test(nombreNormalizado) ? null : tipo;
    }
}

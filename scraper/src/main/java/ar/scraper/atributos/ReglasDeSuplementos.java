package ar.scraper.atributos;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static ar.scraper.atributos.TaxonomiaDeSuplementos.*;

final class ReglasDeSuplementos {

    private ReglasDeSuplementos() {
    }

    private static final String NINGUNO = "";
    private static final String VEGETAL_DE_CATALOGO = "Proteína Vegetal";

    private static final Pattern NO_ES_SUPLEMENTO = palabras(
            "guitarra|cable |keycaps|cartuchera|mug |taza |tazas |jar |tarro |jarron|dispensador|bowl |ollas |sartenes"
                    + "|utensilios|plancha |edt |edp |eau |cologne|muneca|playset|sombrero|colchoneta|sonajero|mordillo"
                    + "|patacleta|pulseras|librogalletas|extractor |rallador|cortina|remera|remeron|musculosa|tinte "
                    + "|vendas |candies|bebote|shaker|botella de agua|botella mezcladora|botella agua|iron drink"
                    + "|propoleo|azafran|spirulina|levadura");

    private static final Pattern REGALO = palabras("shaker|scoop|vaso|botella");
    private static final Pattern ANUNCIA_COMBO = palabras("combo |pack ");
    private static final Pattern PESO = Pattern.compile("\\d\\s*(?:kg|lbs?|libras?)(?![a-z])");
    private static final Pattern CONTENIDO = Pattern.compile("(\\d{1,6})\\s*(?:g|gr|grs|gramos|ml)(?![a-z])");
    private static final Pattern CUENTA =
            Pattern.compile("(\\d{1,6})\\s*(?:caps|capsulas|cápsulas|comp|comprimidos|tabs|u)(?![a-z])");
    private static final int CONTENIDO_MINIMO = 50;
    private static final int CUENTA_MINIMA = 20;

    private static final Pattern MARCA_BULL_BAR = Pattern.compile(" bull bar(?= )");
    private static final Pattern BARRA = palabras("barra |barras |barrita |barritas |bar ");
    private static final Pattern EVIDENCIA_DE_PROTEINA = palabras("prote|whey");
    private static final Set<String> CATEGORIAS_DE_BARRA = Set.of(
            "Barra Proteica", "Proteína", "Proteína Isolada", VEGETAL_DE_CATALOGO, "Snack Proteico");

    private static final Pattern SUERO = palabras("whey");

    private static final Map<String, Pattern> HORNEADOS = reglas(
            ALFAJOR_PROTEICO, "alfajor",
            CUPCAKES_Y_BUDINES, "cupcake|budin|pudding|muffin",
            OMELETTE_PROTEICO, "omelette|omelet ",
            PANCAKE_WAFFLE, "pancake|panqueque|waffle|hotcake",
            COOKIES_PROTEICAS, "cookies? proteic|galletas? proteic|super cookie "
                    + "|protein cookies? (?!and |cream|y cream)");

    private static final Pattern GEL = palabras("gel ");
    private static final Pattern GEL_DEPORTIVO = palabras("enargy|iron|energy|energetico|endurance|recovery|roctane");

    private static final Pattern BEBIDA = palabras(
            "bebida proteica|agua proteica|leche proteica|leche con proteina|leche alta en proteina|protear |drink proteico");
    private static final Pattern BATIDO = palabras("batido |shake ");
    private static final Pattern PARA_TOMAR = palabras("listo para tomar|listo para beber|ready to drink");
    private static final Pattern ENVASE_LIQUIDO = palabras("\\d+ ?ml |botella|listo para");

    private static final Map<String, Pattern> INGREDIENTES = reglas(
            NINGUNO, "snack |snacks |tostada|galletita|galleta|cracker|rice cake|wafer|chips |yogur|yoghurt|helado|flan "
                    + "|mousse proteic|gelatina proteica|postre|pan proteico|pan integral|tortita de arroz",
            PROTEINA_EN_POLVO, "proteina |proteinas |protein |proteins |whey|isolate|isoprot|itholate|caseina|casein"
                    + "|iso gold|iso whey|collagen whey",
            GAINER, "gainer|ganador|hipercalorico|ultra mass|mutant mass|mutantmass|nitrogain|true mass|serious mass|maxi gain",
            CREATINA, "creatin|monohidrato",
            OXIDO_NITRICO, "oxido nitrico|nitric oxide|n o gold|no gold|n o booster|citrulin|citrullin|arginin|l arginin",
            TESTOSTERONA_Y_ZMA, "testo|testrol|tribulus|zma",
            BETA_ALANINA, "beta alanin",
            PRE_WORKOUT, "pre workout|preworkout|pre entren|preentren|pre work |pre intra workout",
            CAFEINA, "cafeina|caffeine",
            CARBOHIDRATOS, "just carbs|carbo complex|carbo energy|carb energy|maltodextrina|dextrosa|waxy"
                    + "|smart carb|high g i |low g i ",
            BCAA, "bcaa|aminoacid|amino |aminos |amin o |aminox|eaa|hmb|taurina",
            MAGNESIO, "magnesi|magtein",
            HIDRATACION, "electrolit|electrolyt|hydroplus|hydro plus|hydromax|hydration|hidratacion|isotonic"
                    + "|sport drink|prosalts|sales minerales",
            GLUTAMINA, "glutamin",
            DESCANSO, "sleep|sueno|relax|rela blend|night formula|calm |melatonina",
            QUEMADOR, "quemador|termogenic|lipoburn|lipo gold|lipo xtreme|adelgazante|carb blocker|24burn|cutter "
                    + "|black cuts|burningology|cla |cla1000",
            CARNITINA, "carnitin|l carnitin|carnigen",
            COLAGENO, "colagen|collagen",
            OMEGA_3, "omega 3|omega3|aceite de pescado|fish oil|krill|dha |epa ",
            ANTIOXIDANTES, "resveratrol|curcum|q10|co q10|coenzima|alfa lipoico|nad |antioxidante",
            COMPLEJO_B, "complejo b |vitamina b|vitaminas b|vitamin b|b12|b6 |b complex|complex b |cianocobalamina|metilcobalamina",
            VITAMINA_D, "vitamina d|vitamin d|vitamins d|vit d|colecalciferol|d3",
            VITAMINA_C, "vitamina c |vitamin c |vit c |acido ascorbico|ascorbico",
            MULTIVITAMINICO, "multivit|multi vitamin|polivitaminico|complejo vitaminico|daily vitamins|all in one vitamin"
                    + "|daily formula|vitaminas minerales",
            DIGESTION, "probiotic|prebiotic|fibra |fiber |digecaps|digestivo|acidophilus|flora |lactasa|enzimas digestivas",
            FOCO, "melena de leon|brain focus|l teanina cafeina|colina |memoria ",
            ZINC, "zinc",
            PASTA_DE_MANI, "pasta de mani|manteca de mani|mantequilla de mani|crema de mani|pasta de almendra"
                    + "|manteca de almendra|mantequilla de almendra|pasta de avellana|crema de avellana|crema avellana",
            FIDEOS_ARROZ, "fideos|arroz|konjac|noodles|cream of rice|lasana de palmitos|spaghetti de palmitos",
            HARINAS_Y_GRANOLA, "avena|harina|granola|cereal|muesli|oatmeal|porridge|copos de",
            SALSAS_Y_ADEREZOS, "mayonesa|mayo |mostaza|ketchup|aderezo|salsa|barbacoa|cheddar|topping proteico",
            MAPLE_SIROPE, "maple|sirope|syrup|jarabe de arce|(?:caramelo|chocolate|frutilla|blueberry)"
                    + "(?: con avellana)? zero calorias",
            MERMELADA_DULCE, "mermelada|jalea|dulce de leche|dulce de membrillo|dulce de batata",
            MIEL_ENDULZANTE, "miel |endulzante|edulcorante|stevia|sucralosa|eritritol|erytritol|xilitol|monk fruit"
                    + "|demerara",
            FRUTOS_SECOS, "frutos secos|almendra|nueces|nuez |castanas|castana de caju|pistacho|mani |semillas|chia ");

    private static final Map<String, Pattern> LINEAS = reglas(
            PROTEINA_EN_POLVO, "syntha|nitro tech|gsw |gold standard 100|muscle infusion",
            PROTEINA_VEGANA, "just plant",
            PRE_WORKOUT, "c4 |pre war|pump v8|pump 3d|tnt |xplode|pre nox",
            QUEMADOR, "hydroxycut|hydroxy max|ripped x |ripped max|therma pro|thermo fuel|lipo 6|lipo6|tx3|animal cuts",
            MULTIVITAMINICO, "animal pak|opti men|opti women",
            SALSAS_Y_ADEREZOS, "mrs taste american burguer",
            MAPLE_SIROPE, "mrs taste caramelo");

    private static final Pattern VEGETAL = palabras("vegan|vegetal|plant |arveja|soja|pea protein");
    private static final Pattern EN_GOMITAS = palabras("gomitas|gummies");

    private static final Map<String, String> SUBTIPO_POR_CATEGORIA = Map.ofEntries(
            Map.entry("Proteína", PROTEINA_EN_POLVO),
            Map.entry("Proteína Isolada", PROTEINA_EN_POLVO),
            Map.entry(VEGETAL_DE_CATALOGO, PROTEINA_VEGANA),
            Map.entry("Barra Proteica", BARRA_PROTEICA),
            Map.entry("Pancake Proteico", PANCAKE_WAFFLE),
            Map.entry("Creatina", CREATINA),
            Map.entry("Pre-Workout", PRE_WORKOUT),
            Map.entry("BCAA", BCAA),
            Map.entry("Gainer", GAINER),
            Map.entry("Colágeno", COLAGENO),
            Map.entry("Magnesio", MAGNESIO),
            Map.entry("Quemadores", QUEMADOR));

    private static final Set<String> CATEGORIAS_DE_POLVO = Set.of("Proteína", "Proteína Isolada", VEGETAL_DE_CATALOGO);
    private static final Pattern PROTEINA_POR_PESO = palabras("protein \\d+ (?:lb|lbs|kg) ");

    static String decidir(String nombre, String categoria) {
        List<String> partes = sinRegalos(nombre);
        String principal = normalizar(String.join(" ", partes));
        if (NO_ES_SUPLEMENTO.matcher(principal).find() || esComboDeProductosDistintos(principal, partes)) {
            return NINGUNO;
        }
        String tipo = porNombre(principal, categoria);
        if (MERMELADA_DULCE.equals(tipo) && CATEGORIAS_DE_POLVO.contains(categoria)
                && PROTEINA_POR_PESO.matcher(principal).find()) tipo = PROTEINA_EN_POLVO;
        if (tipo == null) tipo = SUBTIPO_POR_CATEGORIA.getOrDefault(categoria, NINGUNO);
        return ajustarProteina(tipo, principal, categoria);
    }

    private static List<String> sinRegalos(String nombre) {
        String[] partes = nombre.split("\\+");
        return Arrays.stream(partes)
                .filter(parte -> parte.equals(partes[0]) || !REGALO.matcher(normalizar(parte)).find())
                .toList();
    }

    private static boolean esComboDeProductosDistintos(String principal, List<String> partes) {
        if (partes.size() < 2) return false;
        boolean anunciado = ANUNCIA_COMBO.matcher(principal).find()
                && partes.stream().map(ReglasDeSuplementos::tipoDeParte)
                .filter(tipo -> !tipo.isEmpty()).distinct().count() > 1;
        return anunciado || partes.stream().filter(ReglasDeSuplementos::traeCantidadPropia)
                .map(ReglasDeSuplementos::tipoDeParte).distinct().count() > 1;
    }

    private static String tipoDeParte(String parte) {
        return Objects.toString(porNombre(normalizar(parte), NINGUNO), NINGUNO);
    }

    private static boolean traeCantidadPropia(String parte) {
        String texto = parte.toLowerCase();
        return PESO.matcher(texto).find()
                || superaMinimo(CONTENIDO, texto, CONTENIDO_MINIMO)
                || superaMinimo(CUENTA, texto, CUENTA_MINIMA);
    }

    private static boolean superaMinimo(Pattern patron, String texto, int minimo) {
        return patron.matcher(texto).results().anyMatch(r -> Integer.parseInt(r.group(1)) >= minimo);
    }

    private static String porNombre(String nombre, String categoria) {
        String sinMarca = MARCA_BULL_BAR.matcher(nombre).replaceAll(NINGUNO);
        if (BARRA.matcher(sinMarca).find()) return barra(sinMarca, categoria);
        String tipo = horneado(sinMarca);
        if (tipo != null) return tipo;
        if (GEL.matcher(sinMarca).find() && GEL_DEPORTIVO.matcher(sinMarca).find()) return GELES;
        if (esBebida(sinMarca)) return BEBIDA_PROTEICA;
        tipo = primeroEnElNombre(INGREDIENTES, sinMarca);
        return tipo != null ? tipo : primeroEnElNombre(LINEAS, sinMarca);
    }

    private static String barra(String nombre, String categoria) {
        boolean proteica = CATEGORIAS_DE_BARRA.contains(categoria) || EVIDENCIA_DE_PROTEINA.matcher(nombre).find();
        return proteica ? BARRA_PROTEICA : NINGUNO;
    }

    private static String horneado(String nombre) {
        Matcher suero = SUERO.matcher(nombre);
        int inicioDelSuero = suero.find() ? suero.start() : nombre.length();
        for (Map.Entry<String, Pattern> regla : HORNEADOS.entrySet()) {
            Matcher m = regla.getValue().matcher(nombre);
            if (m.find() && m.start() < inicioDelSuero) return regla.getKey();
        }
        return null;
    }

    private static boolean esBebida(String nombre) {
        if (BEBIDA.matcher(nombre).find()) return true;
        if (BATIDO.matcher(nombre).find() && ENVASE_LIQUIDO.matcher(nombre).find()) return true;
        return PARA_TOMAR.matcher(nombre).find() && EVIDENCIA_DE_PROTEINA.matcher(nombre).find();
    }

    private static String primeroEnElNombre(Map<String, Pattern> reglas, String nombre) {
        String elegido = null;
        int inicio = Integer.MAX_VALUE;
        int largo = 0;
        for (Map.Entry<String, Pattern> regla : reglas.entrySet()) {
            Matcher m = regla.getValue().matcher(nombre);
            if (!m.find()) continue;
            int largoHallado = m.end() - m.start();
            if (m.start() < inicio || (m.start() == inicio && largoHallado > largo)) {
                elegido = regla.getKey();
                inicio = m.start();
                largo = largoHallado;
            }
        }
        return elegido;
    }

    private static String ajustarProteina(String tipo, String nombre, String categoria) {
        if (!PROTEINA_EN_POLVO.equals(tipo) && !PROTEINA_VEGANA.equals(tipo)) return tipo;
        if (EN_GOMITAS.matcher(nombre).find()) return NINGUNO;
        boolean vegetal = VEGETAL_DE_CATALOGO.equals(categoria) || VEGETAL.matcher(nombre).find();
        return vegetal ? PROTEINA_VEGANA : tipo;
    }

    private static Pattern palabras(String alternativas) {
        return Pattern.compile("(?<= )(?:" + alternativas + ")");
    }

    private static Map<String, Pattern> reglas(String... pares) {
        Map<String, Pattern> reglas = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) reglas.put(pares[i], palabras(pares[i + 1]));
        return reglas;
    }
}

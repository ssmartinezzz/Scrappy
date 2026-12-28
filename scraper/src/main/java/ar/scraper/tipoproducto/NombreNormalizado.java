package ar.scraper.tipoproducto;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.medidas.Cantidades;
import ar.scraper.medidas.Numeros;
import ar.scraper.nombre.NameBrands;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class NombreNormalizado {

    private static final Pattern NOTAS = Pattern.compile(
            "\\((?:similar|simil)[^)]*\\)"
                    + "|(?<![a-z0-9])simil(?:ar)?\\s+(?:a\\s+)?\\d+(?:[.,]\\d+)?\\s?(?:gb|tb)?(?:\\s+\\d+\\s?(?:gb|tb))*"
                    + "|\\+\\s?q(?:\\s+[a-z0-9]+)*\\s*$");
    private static final Pattern VELOCIDAD = Pattern.compile(
            "(?<![a-z0-9.,])\\d+(?:[.,]\\d+)?\\s?[mg]b\\s?/\\s?s(?![a-z0-9])"
                    + "|(?<![a-z0-9.,])\\d+(?:[.,]\\d+)?\\s?[mg](?:bps|bs)(?![a-z0-9])");
    private static final Pattern SKU_LOGITECH = Pattern.compile("(?<![a-z0-9])\\d{3}-0\\d{5}(?![a-z0-9])");
    private static final Map<String, String> SINGULAR = Map.of(
            "inalambricos", "inalambrico", "inalambricas", "inalambrica", "alambricos", "alambrico",
            "alambricas", "alambrica", "cableados", "cableado", "botones", "boton", "auriculares", "auricular",
            "teclados", "teclado", "joysticks", "joystick", "mouses", "mouse");
    private static final Pattern MILIMETROS = Pattern.compile("^(\\d{2,3})mm$");
    private static final Pattern PORCENTAJE = Pattern.compile("(?<![a-z0-9.,])\\d{2,3}\\s?%");
    private static final Pattern MAS_PEGADO = Pattern.compile("(?<![a-z0-9])([a-z]{1,2}\\d{1,3})\\+(?![a-z0-9+])");
    private static final Pattern ANIO = Pattern.compile("(?<![a-z0-9.,])20[12]\\d(?![a-z0-9])");
    private static final Pattern CODIGO_DE_CATALOGO = Pattern.compile(
            "(?<![a-z0-9-])(?=[a-z0-9-]*\\d)[a-z0-9]{1,8}(?:-[a-z0-9]{1,8}){2,}(?![a-z0-9-])");
    private static final Pattern M2 = Pattern.compile("(?<![a-z0-9])m\\.2(?![a-z0-9])");
    private static final Pattern PEGADO = Pattern.compile("(?<![a-z0-9])(ssd|hdd|ram)(?=\\d)");
    private static final Pattern TERABYTES = Pattern.compile("(?<![a-z0-9.,])(\\d+(?:[.,]\\d+)?)\\s?tb(?![a-z0-9])");
    private static final Pattern DECIMAL = Pattern.compile("(\\d)[.,](\\d)");
    private static final Pattern SEPARADOR = Pattern.compile("[^a-z0-9]+");
    private static final Pattern FRASE_DE_MARCA = Pattern.compile("(?<![a-z0-9])(%s)(?![a-z0-9])".formatted(
            String.join("|", NameBrands.vocabulario().stream()
                    .filter(m -> m.contains(" ") || m.contains("-")).sorted().toList())));
    private static final Set<String> MARCAS_ADICIONALES = Set.of(
            "toshiba", "biwin", "gskill", "coolermaster", "lianli", "bequiet", "idcooling", "markvision", "memox",
            "afox", "verbatim", "netac", "oreton", "mancer", "aimerican", "wicgtyp", "macrovip", "klevv", "gigastone",
            "aconcawa", "gainward", "tcl", "bgh", "noblex", "hisense", "oppo", "realme", "zte", "tecno", "infinix",
            "nothing", "google", "poco", "honor", "vivo", "ubiquiti", "linksys", "netgear", "dlink", "zyxel", "cudy",
            "arkham", "twinmos", "copious", "puskill", "mushkin", "geil", "kingmax", "colorful", "maxsun", "arktek",
            "gamdias", "sentey", "evolabs", "lenovo", "ezviz", "dahua", "imou", "tplink", "kingston", "hiksemi", "sandisk", "teamgroup", "gadnic");
    private static final Set<String> MARCAS = vocabulario();

    private final String texto;
    private final Map<String, List<Double>> medidas = new HashMap<>();
    private final List<String> palabras;
    private final Set<String> marcas;

    private NombreNormalizado(String nombre) {
        String t = AccentStripper.strip(nombre.toLowerCase(Locale.ROOT));
        t = NOTAS.matcher(t).replaceAll(" ");
        t = PORCENTAJE.matcher(t).replaceAll(" ");
        t = CODIGO_DE_CATALOGO.matcher(t).replaceAll(" ");
        t = ANIO.matcher(t).replaceAll(" ");
        t = MAS_PEGADO.matcher(t).replaceAll("$1 plus ");
        t = SKU_LOGITECH.matcher(t).replaceAll(" ");
        t = VELOCIDAD.matcher(t).replaceAll(" ");
        t = M2.matcher(t).replaceAll("m2");
        t = SWITCH.matcher(t).replaceAll(m -> " switch" + (m.group(1) != null ? m.group(1) : m.group(2)) + " ");
        t = GSKILL.matcher(t).replaceAll("gskill");
        t = FRASES_FIJAS.matcher(t).replaceAll(m -> FRASES.get(m.group(1)));
        t = WRAITH.matcher(t).replaceAll(" con cooler wraith ");
        t = PEGADO.matcher(t).replaceAll("$1 ");
        t = frasesDeMarca(t);
        t = TERABYTES.matcher(t).replaceAll(m -> Math.round(Numeros.parsear(m.group(1)) * 1000) + "gb");
        this.texto = t;
        String paraMedidas = RED_MOVIL.matcher(t).replaceAll(" net$1g ");
        String resto = Cantidades.extraer(paraMedidas, (dimension, valor) ->
                medidas.computeIfAbsent(dimension, k -> new ArrayList<>()).add(valor));
        resto = DECIMAL.matcher(resto).replaceAll("$1p$2");
        List<String> tokens = new ArrayList<>();
        for (String w : SEPARADOR.split(resto)) {
            if (!w.isEmpty()) tokens.add(SINGULAR.getOrDefault(w, MILIMETROS.matcher(w).replaceAll("$1")));
        }
        this.palabras = Collections.unmodifiableList(tokens);
        Set<String> encontradas = new LinkedHashSet<>();
        for (String w : tokens) {
            if (MARCAS.contains(w)) encontradas.add(NameBrands.canonica(w));
        }
        this.marcas = Collections.unmodifiableSet(encontradas);
    }

    public static NombreNormalizado de(String nombre) {
        return new NombreNormalizado(nombre);
    }

    private static Set<String> vocabulario() {
        Set<String> todas = new LinkedHashSet<>(MARCAS_ADICIONALES);
        for (String m : NameBrands.vocabulario()) {
            todas.add(m.replaceAll("[ -]", ""));
        }
        todas.removeIf(m -> m.equals("amd") || m.equals("intel"));
        return Set.copyOf(todas);
    }

    private static String frasesDeMarca(String t) {
        return FRASE_DE_MARCA.matcher(t).replaceAll(m -> NameBrands.canonica(m.group(1)).replaceAll("[ -]", ""));
    }

    public String texto() {
        return texto;
    }

    public List<String> palabras() {
        return palabras;
    }

    public Set<String> marcas() {
        return marcas;
    }

    public boolean tiene(String palabra) {
        return palabras.contains(palabra);
    }

    public boolean tieneAlguna(Set<String> candidatas) {
        for (String w : palabras) {
            if (candidatas.contains(w)) return true;
        }
        return false;
    }

    public boolean contiene(Pattern patron) {
        return patron.matcher(texto).find();
    }

    public List<Double> medida(String dimension) {
        return medidas.getOrDefault(dimension, List.of());
    }

    public SortedSet<Integer> capacidadesGb() {
        SortedSet<Integer> capacidades = new TreeSet<>();
        for (double v : medida("cap")) {
            long gb = Math.round(v);
            capacidades.add((int) (gb >= 1024 && gb % 1024 == 0 ? gb / 1024 * 1000 : gb));
        }
        return capacidades;
    }

    public SortedSet<Integer> potenciasW() {
        SortedSet<Integer> potencias = new TreeSet<>();
        for (double v : medida("pot")) potencias.add((int) Math.round(v));
        return potencias;
    }

    public SortedSet<String> residuo(Predicate<String> ruido, boolean coloresSonLinea) {
        SortedSet<String> residuo = new TreeSet<>();
        for (String w : palabras) {
            if (MARCAS.contains(w) || ruido.test(w) || RUIDO_COMUN.contains(w)) continue;
            if (!coloresSonLinea && COLORES.contains(w)) continue;
            residuo.add(w);
        }
        return residuo;
    }

    public static Set<String> colores() {
        return COLORES;
    }

    static boolean esRelleno(String palabra) {
        return RUIDO_COMUN.contains(palabra) || COLORES.contains(palabra);
    }

    private static final Set<String> COLORES = Set.of(
            "negro", "negra", "blanco", "blanca", "gris", "rojo", "roja", "azul", "verde", "rosa", "rosado", "celeste",
            "violeta", "dorado", "plateado", "naranja", "amarillo", "lila", "black", "white", "red", "blue", "green",
            "grey", "gray", "silver", "pink", "purple", "color", "marron", "beige", "oscuro", "claro", "transparente",
            "midnight", "graphite", "lilac", "titanium", "natural", "desert", "coral", "mint", "lavender", "obsidian",
            "onyx", "navy", "teal", "cream", "bronze", "cobalt", "jade", "starlight", "phantom", "ocean", "forest",
            "sunset", "sand", "stone", "charcoal", "emerald", "light", "dark", "magenta", "turquesa", "cyan", "mate",
            "matte", "silhouette", "marfil", "ivory", "pearl", "grafito", "lavanda", "menta", "arena", "dorada",
            "plateada", "bordo", "off", "yellow", "orange", "camo", "rose", "cosmic", "camuflado", "blancos", "blancas", "negros", "negras",
            "grises", "rojos", "azules", "verdes", "rosas", "amarilla", "morado", "morada", "crema");
    private static final Set<String> RUIDO_COMUN = Set.of(
            "de", "del", "la", "el", "los", "las", "para", "con", "sin", "y", "en", "por", "al", "un", "una", "nuevo", "original", "nueva", "for", "and", "the", "with", "of", "to", "by", "on", "o", "e");
    private static final Pattern GSKILL = Pattern.compile("(?<![a-z0-9])g\\.?\\s?skill(?![a-z0-9])");
    private static final Map<String, String> FRASES = Map.ofEntries(
            Map.entry("t-force", "tforce"),
            Map.entry("iron wolf", "ironwolf"),
            Map.entry("sky hawk", "skyhawk"),
            Map.entry("data traveler", "datatraveler"),
            Map.entry("pro art", "proart"),
            Map.entry("wi-fi", "wifi"),
            Map.entry("low profile", "lowprofile"),
            Map.entry("pci-e", "pcie"),
            Map.entry("playstation 5", "ps5"),
            Map.entry("playstation 4", "ps4"),
            Map.entry("comfort plus", " "),
            Map.entry("low-profile", "lowprofile"));
    private static final Pattern FRASES_FIJAS = Pattern.compile("(?<![a-z0-9])(%s)(?![a-z0-9])".formatted(
            String.join("|", FRASES.keySet())));
    private static final Pattern SWITCH = Pattern.compile(
            "(?<![a-z0-9])(?:(red|blue|brown|black|yellow|silver|pink|white|green|purple|orange)\\s+switch(?:es)?"
                    + "|switch(?:es)?\\s+(red|blue|brown|black|yellow|silver|pink|white|green|purple|orange))(?![a-z0-9])");
    private static final Pattern RED_MOVIL = Pattern.compile("(?<![a-z0-9.,])([2-5])\\s?g(?![a-z0-9])");
    private static final Pattern WRAITH = Pattern.compile("\\+\\s*(?:amd\\s+)?wraith(?:\\s+[a-z]+)*?\\s+cooler");
}

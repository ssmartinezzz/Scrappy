package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public final class SupplementSizeParser {

    private SupplementSizeParser() {}

    public record Tamano(FamiliaDeTamanio familia, double magnitud) {
        public static final Tamano DESCONOCIDO = new Tamano(FamiliaDeTamanio.DESCONOCIDA, 0.0);

        public boolean conocido() { return familia.conocida(); }
    }

    private enum Clase { METRICA, IMPERIAL, VOLUMEN, PIEZA, GENERICA, PORCION }

    private record Unidad(Clase clase, double factor, String sustantivo) { }

    private static final String UNIDAD = "unidad";
    private static final String BARRA = "barra";
    private static final String GOMITA = "gomita";
    private static final String SOFTGEL = "softgel";
    private static final double GRAMOS_POR_LIBRA = 453.592;
    private static final double TOLERANCIA_ENTRE_SISTEMAS = 0.2;
    private static final double GRAMOS_MAXIMOS_DE_UNA_PORCION = 60.0;
    private static final double GRAMOS_MINIMOS_DE_UN_ENVASE = 150.0;
    private static final double ENVASES_MAXIMOS_POR_PACK = 6.0;

    private static final Map<String, Unidad> UNIDADES = unidades();

    private static final Pattern MEDIDA =
            Pattern.compile("(\\d++(?:[.,]\\d++)?+)\\s*+(?:mini )?+(cm3|fl ?oz|[a-z]++)");
    private static final Pattern DECLARA_PROTEINA = Pattern.compile("\\s*+(?:de )?+prote");
    private static final Pattern CANTIDAD_POR_CONTENIDO = Pattern.compile(
            "(?<![a-z0-9.,-])(\\d{1,2}+)x ?+(?=\\d[\\d.,]*+ ?+(?:gr?s?|gramos|ml|kg)\\b)");
    private static final Pattern CANTIDAD_DE_PACK =
            Pattern.compile("(?:caja (?:x|por)|(?:combo|shake) x) ?+(\\d{1,2}+)(?![\\d.,])");
    private static final Pattern CANTIDAD_SUELTA = Pattern.compile(
            "(?<![a-z0-9])x ?+(\\d{1,2}+)(?![\\d.,])(?! ?+(?:gr?s?|gramos|ml|kg|lbs?)\\b)");
    private static final Pattern MARCA_CON_BAR = Pattern.compile("bull bar");
    private static final Pattern ES_BARRA = Pattern.compile("\\b(?:barra|barras|barrita|barritas|bar)\\b");
    private static final Pattern VIENE_EN_PIEZAS =
            Pattern.compile("\\b(?:barra|barras|barrita|barritas|bar|alfajor|gel|cookie|snack|wafer)\\b");
    private static final Pattern ES_GOMITA = Pattern.compile("\\b(?:gomitas?|gummies|gummy)\\b");

    public static Tamano parse(String nombre) {
        if (StringUtils.isBlank(nombre)) return Tamano.DESCONOCIDO;
        return leer(normalizar(nombre)).tamano();
    }

    public static String sustantivo(String nombre) {
        if (StringUtils.isBlank(nombre)) return UNIDAD;
        return leer(normalizar(nombre)).sustantivo();
    }

    private static String normalizar(String nombre) {
        return MARCA_CON_BAR.matcher(AccentStripper.strip(nombre.toLowerCase()).replace('ê', 'e')).replaceAll(" ");
    }

    private static Lectura leer(String n) {
        Lectura lectura = new Lectura(n);
        Matcher m = MEDIDA.matcher(n);
        while (m.find()) {
            anotar(lectura, m);
        }
        lectura.generica(mayor(n, CANTIDAD_POR_CONTENIDO));
        lectura.generica(mayor(n, CANTIDAD_DE_PACK));
        if (lectura.vieneEnPiezas()) lectura.generica(mayor(n, CANTIDAD_SUELTA));
        return lectura;
    }

    private static void anotar(Lectura lectura, Matcher m) {
        Unidad unidad = unidadDe(lectura.nombre, m);
        if (unidad == null) return;
        double valor = parseNumero(m.group(1), unidad.factor() == 1.0) * unidad.factor();
        switch (unidad.clase()) {
            case METRICA -> {
                if (!declaraProteina(lectura.nombre, m.end(), valor)) lectura.metrica = Math.max(lectura.metrica, valor);
            }
            case IMPERIAL -> lectura.imperial = Math.max(lectura.imperial, valor);
            case VOLUMEN -> lectura.volumen = Math.max(lectura.volumen, valor);
            case PIEZA -> lectura.pieza(valor, unidad.sustantivo());
            case GENERICA -> lectura.generica(valor);
            case PORCION -> lectura.porciones = Math.max(lectura.porciones, valor);
        }
    }

    private static Unidad unidadDe(String nombre, Matcher m) {
        String palabra = m.group(2);
        boolean seguidaDeGuion = nombre.startsWith("-", m.end());
        if ("l".equals(palabra) && seguidaDeGuion) return null;
        if ("k".equals(palabra) && !esDecimal(m.group(1))) return null;
        return UNIDADES.get(palabra);
    }

    private static boolean esDecimal(String numero) {
        return numero.indexOf('.') >= 0 || numero.indexOf(',') >= 0;
    }

    private static boolean declaraProteina(String nombre, int desde, double gramos) {
        return gramos <= GRAMOS_MAXIMOS_DE_UNA_PORCION
                && DECLARA_PROTEINA.matcher(nombre).region(desde, nombre.length()).lookingAt();
    }

    private static double mayor(String nombre, Pattern patron) {
        double mayor = 0.0;
        Matcher m = patron.matcher(nombre);
        while (m.find()) {
            mayor = Math.max(mayor, Double.parseDouble(m.group(1)));
        }
        return mayor;
    }

    private static double parseNumero(String raw, boolean admiteMiles) {
        String s = raw.replace(',', '.');
        int punto = s.indexOf('.');
        if (admiteMiles && punto >= 0 && s.length() - punto == 4 && !s.startsWith("0.")) {
            s = s.substring(0, punto) + s.substring(punto + 1);
        }
        return Double.parseDouble(s);
    }

    private static final class Lectura {
        private final String nombre;
        private double metrica;
        private double imperial;
        private double volumen;
        private double piezas;
        private double genericas;
        private double porciones;
        private String sustantivoDePieza;

        private Lectura(String nombre) {
            this.nombre = nombre;
        }

        private void pieza(double valor, String sustantivo) {
            if (valor > piezas) {
                piezas = valor;
                sustantivoDePieza = sustantivo;
            }
        }

        private void generica(double valor) {
            genericas = Math.max(genericas, valor);
        }

        private boolean vieneEnPiezas() {
            return VIENE_EN_PIEZAS.matcher(nombre).find();
        }

        private double masa() {
            double mayor = Math.max(metrica, imperial);
            boolean mismoContenido = metrica > 0 && imperial > 0
                    && Math.abs(metrica - imperial) <= TOLERANCIA_ENTRE_SISTEMAS * mayor;
            return mismoContenido ? metrica : mayor;
        }

        private boolean mandaElVolumen() {
            return volumen > 0 && masa() <= GRAMOS_MAXIMOS_DE_UNA_PORCION;
        }

        private boolean esPackDeEnvases() {
            return genericas <= ENVASES_MAXIMOS_POR_PACK
                    && masa() >= GRAMOS_MINIMOS_DE_UN_ENVASE
                    && !vieneEnPiezas();
        }

        private Tamano tamano() {
            if (piezas > 0) return conteo(Math.max(piezas, genericas));
            if (genericas > 0) return deGenericas();
            if (mandaElVolumen()) return new Tamano(FamiliaDeTamanio.VOLUMEN, volumen);
            if (masa() > 0) return new Tamano(FamiliaDeTamanio.MASA, masa());
            if (porciones > 0) return conteo(porciones);
            return Tamano.DESCONOCIDO;
        }

        private Tamano deGenericas() {
            if (mandaElVolumen()) return new Tamano(FamiliaDeTamanio.VOLUMEN, genericas * volumen);
            if (esPackDeEnvases()) return new Tamano(FamiliaDeTamanio.MASA, genericas * masa());
            return conteo(genericas);
        }

        private static Tamano conteo(double valor) {
            return new Tamano(FamiliaDeTamanio.CONTEO, valor);
        }

        private String sustantivo() {
            if (sustantivoDePieza != null) return comoSoftgel(sustantivoDePieza);
            if (ES_GOMITA.matcher(nombre).find()) return GOMITA;
            if (genericas > 0) return ES_BARRA.matcher(nombre).find() ? BARRA : UNIDAD;
            return porciones > 0 ? "porción" : UNIDAD;
        }

        private String comoSoftgel(String sustantivo) {
            return "cápsula".equals(sustantivo) && nombre.contains(SOFTGEL) ? SOFTGEL : sustantivo;
        }
    }

    private static Map<String, Unidad> unidades() {
        Map<String, Unidad> m = new HashMap<>();
        registrar(m, new Unidad(Clase.METRICA, 1000.0, ""), "kilogramos", "kilogramo", "kilos", "kilo", "kg", "k");
        registrar(m, new Unidad(Clase.METRICA, 1.0, ""), "gramos", "gramo", "grs", "gr", "gs", "g");
        registrar(m, new Unidad(Clase.IMPERIAL, GRAMOS_POR_LIBRA, ""), "libras", "libra", "lbs", "lb");
        registrar(m, new Unidad(Clase.IMPERIAL, 28.3495, ""), "onzas", "onza", "oz");
        registrar(m, new Unidad(Clase.VOLUMEN, 1000.0, ""), "litros", "litro", "lts", "lt", "l");
        registrar(m, new Unidad(Clase.VOLUMEN, 1.0, ""), "ml", "cc", "cm3");
        registrar(m, new Unidad(Clase.VOLUMEN, 29.5735, ""), "fl oz", "floz");
        registrar(m, pieza("cápsula"), "capsulas", "capsula", "capsules", "caps", "cap");
        registrar(m, pieza("comprimido"), "comprimidos", "comprimido", "comp", "caplets");
        registrar(m, pieza("tableta"), "tabletas", "tableta", "tablets", "tables", "tabls", "tabs", "tab");
        registrar(m, pieza(SOFTGEL), "softgels", SOFTGEL, "softg");
        registrar(m, pieza("perla"), "perlas", "perla");
        registrar(m, pieza("sobre"), "sobres", "sobre", "sob", "sachets", "sachet", "saches", "sache");
        registrar(m, pieza(BARRA), "barras", BARRA, "barritas", "barrita");
        registrar(m, pieza(GOMITA), "gomitas", GOMITA, "gummies");
        registrar(m, pieza(UNIDAD), "sticks", "packs");
        registrar(m, new Unidad(Clase.GENERICA, 1.0, UNIDAD), "unidades", UNIDAD, "unid", "uni", "un", "u");
        registrar(m, new Unidad(Clase.PORCION, 1.0, ""), "porciones", "porcion", "servicios", "servicio",
                "servings", "serving", "servs", "serv", "srv", "dosis");
        return Map.copyOf(m);
    }

    private static Unidad pieza(String sustantivo) {
        return new Unidad(Clase.PIEZA, 1.0, sustantivo);
    }

    private static void registrar(Map<String, Unidad> unidades, Unidad unidad, String... palabras) {
        for (String palabra : palabras) {
            unidades.put(palabra, unidad);
        }
    }
}

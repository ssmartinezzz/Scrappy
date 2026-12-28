package ar.scraper.classification;

import java.util.Map;
import java.util.Set;

public final class CategoriasPartidas {

    public static final String ACCESORIO_DE_CELULAR = "Accesorio de Celular";
    public static final String INSUMO_DE_IMPRESION = "Insumo de Impresión";
    public static final String CORREA_DE_RELOJ = "Correa de Reloj";
    public static final String PASTA_TERMICA = "Pasta Térmica";
    public static final String REPUESTO_DE_ELECTRODOMESTICO = "Repuesto de Electrodoméstico";
    public static final String SOPORTE_TV = "Soporte TV";

    public static final String MESA_DE_EXTERIOR = "Mesa de Exterior";
    public static final String SILLA_DE_EXTERIOR = "Silla de Exterior";
    public static final String SILLON_DE_EXTERIOR = "Sillón de Exterior";
    public static final String JUEGO_DE_JARDIN = "Juego de Jardín";
    public static final String JUEGO_DE_COMEDOR = "Juego de Comedor";

    public static final String MUEBLE_DE_COCINA = "Mueble de Cocina";
    public static final String RACK_DE_TV = "Rack de TV";
    public static final String MESA_DE_LUZ = "Mesa de Luz";
    public static final String COMODA_Y_CHIFONIER = "Cómoda y Chifonier";
    public static final String BIBLIOTECA = "Biblioteca";
    public static final String VAJILLERO_Y_APARADOR = "Vajillero y Aparador";
    public static final String ZAPATERO = "Zapatero";

    public static final String CAFETERA = "Cafetera";
    public static final String LICUADORA_Y_PROCESADORA = "Licuadora y Procesadora";
    public static final String BATIDORA_Y_MIXER = "Batidora y Mixer";
    public static final String FREIDORA_DE_AIRE = "Freidora de Aire";
    public static final String PAVA_ELECTRICA = "Pava Eléctrica";
    public static final String TOSTADORA_Y_SANDWICHERA = "Tostadora y Sandwichera";
    public static final String CUIDADO_PERSONAL = "Cuidado Personal";
    public static final String PLANCHA_Y_COSTURA = "Plancha y Costura";
    public static final String BALANZA = "Balanza";
    public static final String COCINA = "Cocina";
    public static final String HORNO = "Horno";
    public static final String ANAFE = "Anafe";
    public static final String MICROONDAS = "Microondas";
    public static final String FREEZER = "Freezer";
    public static final String CAVA_Y_EXHIBIDORA = "Cava y Exhibidora";
    public static final String SECARROPAS = "Secarropas";
    public static final String LAVAVAJILLAS = "Lavavajillas";
    public static final String CAMPANA = "Campana";
    public static final String PURIFICADOR_DE_COCINA = "Purificador de Cocina";
    public static final String EXTRACTOR = "Extractor";

    public static final String LAMPARA_Y_APLIQUE = "Lámpara y Aplique";
    public static final String LAMPARITA = "Lamparita";
    public static final String REFLECTOR = "Reflector";
    public static final String ILUMINACION_DE_EXTERIOR = "Iluminación de Exterior";
    public static final String TIRA_LED_Y_ACCESORIO = "Tira LED y Accesorio de Iluminación";
    public static final String NEUMATICO = "Neumático";
    private static final String OTROS = "Otros";
    public static final String HIGIENE_PERSONAL = "Higiene Personal";
    public static final String SEGURIDAD_DEL_HOGAR = "Seguridad del Hogar";
    public static final String SOGA_Y_CADENA = "Soga y Cadena";
    public static final String BURLETE = "Burlete";
    public static final String REJILLA_Y_DESAGUE = "Rejilla y Desagüe";

    private static final String ILUMINACION = "Iluminación";
    private static final String ACCESORIO_DE_PINTURA = "Accesorio de Pintura";
    private static final String ACCESORIO_DE_HERRAMIENTA = "Accesorio de Herramienta";
    private static final String HERRAMIENTA_MANUAL = "Herramienta Manual";
    private static final String BATERIA_DE_AUTO = "Batería de Auto";
    private static final String VINILO = "Vinilo Decorativo";

    private static final String PEQUENO = "Pequeño Electrodoméstico";
    private static final String COCINA_Y_HORNO = "Cocina y Horno";
    private static final String HELADERA = "Heladera";
    private static final String LAVARROPAS = "Lavarropas";
    private static final String CAMPANA_Y_EXTRACTOR = "Campana y Extractor";
    private static final String CALEFACTOR = "Calefactor";
    private static final String ASPIRADORA = "Aspiradora";
    private static final String CABELLO = "Cuidado del Cabello";
    private static final String MUEBLE = "Mueble";
    private static final String PLACARD = "Placard";
    private static final String MESA = "Mesa";
    private static final String SILLA = "Silla";
    private static final String SILLON = "Sillón";
    private static final String MUEBLE_DE_EXTERIOR = "Mueble de Exterior";

    private static final Set<String> DE_EXTERIOR = Set.of(MESA_DE_EXTERIOR, SILLA_DE_EXTERIOR, SILLON_DE_EXTERIOR, JUEGO_DE_JARDIN);

    private static final Map<String, Set<String>> REUBICADAS = Map.ofEntries(
        Map.entry(MESA, Set.of(MUEBLE_DE_EXTERIOR, MUEBLE)),
        Map.entry(SILLA, Set.of(MUEBLE_DE_EXTERIOR, MESA, MUEBLE)),
        Map.entry(SILLON, Set.of(MUEBLE_DE_EXTERIOR, MESA, MUEBLE)),
        Map.entry("Caja de Herramientas", Set.of(MUEBLE_DE_EXTERIOR, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Escalera", Set.of(MUEBLE_DE_EXTERIOR, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Equipamiento Deportivo", Set.of(MUEBLE_DE_EXTERIOR)),
        Map.entry("Juguete", Set.of(MUEBLE_DE_EXTERIOR)),
        Map.entry("Juego de Mesa", Set.of(MESA)),
        Map.entry("Estantería", Set.of(MESA)),
        Map.entry("Escritorio", Set.of(MESA, PLACARD, MUEBLE)),
        Map.entry("Bacha", Set.of(MUEBLE)),
        Map.entry("Llave de Luz", Set.of(ILUMINACION, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Pila", Set.of(BATERIA_DE_AUTO)),
        Map.entry("Herramienta de Auto", Set.of(BATERIA_DE_AUTO, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Líquido Automotor", Set.of(BATERIA_DE_AUTO)),
        Map.entry(ACCESORIO_DE_HERRAMIENTA, Set.of(BATERIA_DE_AUTO)),
        Map.entry("Lija", Set.of(ACCESORIO_DE_PINTURA, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Enduido", Set.of(ACCESORIO_DE_PINTURA)),
        Map.entry("Pintura", Set.of(ACCESORIO_DE_PINTURA)),
        Map.entry("TV y Audio", Set.of(VINILO)),
        Map.entry("Seguridad Vial", Set.of(VINILO, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Taladro", Set.of(HERRAMIENTA_MANUAL)),
        Map.entry("Herramienta Eléctrica", Set.of(HERRAMIENTA_MANUAL, ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Térmica", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry(BATERIA_DE_AUTO, Set.of("Herramienta de Auto")),
        Map.entry("Ficha y Prolongador", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Protección Personal", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Guante de Trabajo", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Caja Eléctrica", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Fijación", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Lubricante", Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry(HERRAMIENTA_MANUAL, Set.of(ACCESORIO_DE_HERRAMIENTA)),
        Map.entry("Bazar", Set.of(PEQUENO)),
        Map.entry("Conservadora", Set.of(HELADERA)),
        Map.entry("Accesorio de Pileta", Set.of(ASPIRADORA)),
        Map.entry("Herraje", Set.of(PLACARD, MUEBLE, VINILO)),
        Map.entry("Cama", Set.of(PLACARD, MUEBLE)),
        Map.entry("Depósito de Jardín", Set.of(PLACARD)),
        Map.entry(PLACARD, Set.of(MUEBLE)),
        Map.entry("Artículo de Bebé", Set.of(SILLON, PLACARD)));

    private static final Map<String, Set<String>> ORIGENES_POR_DESTINO = Map.ofEntries(
        Map.entry(ACCESORIO_DE_CELULAR, Set.of("Celular")),
        Map.entry(INSUMO_DE_IMPRESION, Set.of("Impresión")),
        Map.entry(CORREA_DE_RELOJ, Set.of("Reloj")),
        Map.entry(PASTA_TERMICA, Set.of("Cooler")),
        Map.entry(REPUESTO_DE_ELECTRODOMESTICO, Set.of("Pequeño Electrodoméstico", "Calefactor", "Aspiradora", "Accesorio de Caño")),
        Map.entry(SOPORTE_TV, Set.of("TV y Audio")),
        Map.entry(MESA_DE_EXTERIOR, Set.of(MESA, MUEBLE_DE_EXTERIOR)),
        Map.entry(SILLA_DE_EXTERIOR, Set.of(SILLA, MUEBLE_DE_EXTERIOR)),
        Map.entry(SILLON_DE_EXTERIOR, Set.of(SILLON, MUEBLE_DE_EXTERIOR)),
        Map.entry(JUEGO_DE_JARDIN, Set.of(MESA, SILLA, SILLON, MUEBLE_DE_EXTERIOR)),
        Map.entry(JUEGO_DE_COMEDOR, Set.of(MESA, MUEBLE_DE_EXTERIOR)),
        Map.entry(MUEBLE_DE_COCINA, Set.of(MUEBLE, MESA, PLACARD)),
        Map.entry(RACK_DE_TV, Set.of(MUEBLE, MESA)),
        Map.entry(MESA_DE_LUZ, Set.of(MUEBLE, MESA, PLACARD)),
        Map.entry(COMODA_Y_CHIFONIER, Set.of(MUEBLE, PLACARD)),
        Map.entry(BIBLIOTECA, Set.of(MUEBLE, MESA, PLACARD)),
        Map.entry(VAJILLERO_Y_APARADOR, Set.of(MUEBLE, MESA)),
        Map.entry(ZAPATERO, Set.of(MUEBLE, PLACARD)),
        Map.entry(LAMPARA_Y_APLIQUE, Set.of(ILUMINACION)),
        Map.entry(LAMPARITA, Set.of(ILUMINACION)),
        Map.entry(REFLECTOR, Set.of(ILUMINACION)),
        Map.entry(ILUMINACION_DE_EXTERIOR, Set.of(ILUMINACION)),
        Map.entry(TIRA_LED_Y_ACCESORIO, Set.of(ILUMINACION)),
        Map.entry(NEUMATICO, Set.of("Accesorio de Auto")),
        Map.entry(HIGIENE_PERSONAL, Set.of(OTROS)),
        Map.entry(SEGURIDAD_DEL_HOGAR, Set.of(OTROS)),
        Map.entry(SOGA_Y_CADENA, Set.of(OTROS)),
        Map.entry(BURLETE, Set.of(OTROS)),
        Map.entry(REJILLA_Y_DESAGUE, Set.of(OTROS)),
        Map.entry(CAFETERA, Set.of(PEQUENO)),
        Map.entry(LICUADORA_Y_PROCESADORA, Set.of(PEQUENO)),
        Map.entry(BATIDORA_Y_MIXER, Set.of(PEQUENO)),
        Map.entry(FREIDORA_DE_AIRE, Set.of(PEQUENO)),
        Map.entry(PAVA_ELECTRICA, Set.of(PEQUENO)),
        Map.entry(TOSTADORA_Y_SANDWICHERA, Set.of(PEQUENO)),
        Map.entry(CUIDADO_PERSONAL, Set.of(PEQUENO, CABELLO, CAMPANA_Y_EXTRACTOR, HIGIENE_PERSONAL)),
        Map.entry(PLANCHA_Y_COSTURA, Set.of(PEQUENO, ASPIRADORA)),
        Map.entry(BALANZA, Set.of(PEQUENO)),
        Map.entry(COCINA, Set.of(COCINA_Y_HORNO)),
        Map.entry(HORNO, Set.of(COCINA_Y_HORNO, PEQUENO)),
        Map.entry(ANAFE, Set.of(COCINA_Y_HORNO)),
        Map.entry(MICROONDAS, Set.of(COCINA_Y_HORNO)),
        Map.entry(FREEZER, Set.of(HELADERA)),
        Map.entry(CAVA_Y_EXHIBIDORA, Set.of(HELADERA)),
        Map.entry(SECARROPAS, Set.of(LAVARROPAS)),
        Map.entry(LAVAVAJILLAS, Set.of(LAVARROPAS)),
        Map.entry(CAMPANA, Set.of(CAMPANA_Y_EXTRACTOR)),
        Map.entry(PURIFICADOR_DE_COCINA, Set.of(CAMPANA_Y_EXTRACTOR)),
        Map.entry(EXTRACTOR, Set.of(CAMPANA_Y_EXTRACTOR)));

    private CategoriasPartidas() {
    }

    public static Set<String> destinos() {
        return ORIGENES_POR_DESTINO.keySet();
    }

    public static boolean esDestino(String categoria) {
        return categoria != null && ORIGENES_POR_DESTINO.containsKey(categoria);
    }

    public static boolean esDeExterior(String categoria) {
        return categoria != null && DE_EXTERIOR.contains(categoria);
    }

    public static boolean volveriaAlOrigen(String actual, String propuesta) {
        if (actual == null || propuesta == null) return false;
        if (REUBICADAS.getOrDefault(actual, Set.of()).contains(propuesta)) return true;
        return ORIGENES_POR_DESTINO.getOrDefault(actual, Set.of()).contains(propuesta);
    }
}

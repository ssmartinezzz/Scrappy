package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class RescateDeOtros {

    private static final String OTROS = "Otros";
    private static final Set<String> RUBROS = Set.of("hogar", "construccion", "electrodomesticos");
    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final String BAZAR = "Bazar";
    private static final String PINTURA = "Pintura";
    private static final String HERRAMIENTA_MANUAL = "Herramienta Manual";
    private static final String ARTICULO_DE_BEBE = "Artículo de Bebé";
    private static final String ACCESORIO_DE_BANIO = "Accesorio de Baño";
    private static final String ARTICULO_DE_LIMPIEZA = "Artículo de Limpieza";
    private static final String ACCESORIO_DE_FITNESS = "Accesorio de Fitness";
    private static final String JUGUETE = "Juguete";
    private static final String LIBRERIA = "Librería";
    private static final String MASCOTA = "Accesorio para Mascota";

    private record Regla(Pattern patron, String destino) {
    }

    private static final List<Regla> POR_NOMBRE = List.of(
            regla("^(?:cepillo (?:dental|de dientes)|crema dental|pasta dental|hilo dental|enjuague bucal|irrigador bucal"
                    + "|jabon (?:liquido (?!ropa)|en barra|de tocador)|recarga jabon|toallas? (?:femeninas?|higienicas?)|tampones|protectores diarios|copa menstrual"
                    + "|maquinas? (?:de afeitar descartables?|para afeitar)|cartuchos (?:gillette|para afeitar|maquina))\\b",
                    CategoriasPartidas.HIGIENE_PERSONAL),
            regla("^(?:(?:kit|central|sistema)(?: de)? alarma|alarma|sensor (?:magnetico|de movimiento|de puerta)"
                    + "|detector de (?:humo|gas|monoxido|fugas?)|caja fuerte|timbre|portero|videoportero|video portero)\\b",
                    CategoriasPartidas.SEGURIDAD_DEL_HOGAR),
            regla("^(?:soga(?! de (?:saltar|tricep))(?! randers| ranbak| crossfit| de cable)|piolin|eslabon|cadena (?:de )?acero|cadena galvanizada"
                    + "|hilo (?:de )?(?:polipropileno|algodon))\\b", CategoriasPartidas.SOGA_Y_CADENA),
            regla("^(?:kit )?burletes?\\b", CategoriasPartidas.BURLETE),
            regla("^(?:rejilla|desague|reja inoxidable para desague)\\b", CategoriasPartidas.REJILLA_Y_DESAGUE),
            regla("^(?:esmalte|barniz|latex|ignifugo|aerosol(?! adhesivo| lubricante| desodorante| antiadherente| sellador| impermeabilizante))\\b|^(?:petrilac|cristalba)\\b|\\bconvertidor de oxido\\b",
                    PINTURA),
            regla("^(?:membrana|venda|aerosol (?:sellador|impermeabilizante))\\b", "Impermeabilizante"),
            regla("^(?:espatula|escuadra|prensa tipo|llave ajustable|cortadora (?:de )?ceramica|maletin de herramientas"
                    + "|juego de [0-9]* ?(?:llaves|destornilladores|tubos)|set juego de tubos)\\b", HERRAMIENTA_MANUAL),
            regla("^(?:repuesto (?:\\w+ ){0,3}rodillo|rodillo (?:lana|pintor)|repuesto para rodillo)\\b|^bandeja .*\\b(?:pintor|rodillo)\\b",
                    "Accesorio de Pintura"),
            regla("^pistola (?:para )?pintar\\b|^maquina (?:de |para )?pintar\\b|^generador\\b", "Herramienta Eléctrica"),
            regla("^cinta (?!metrica)(?:de embalaje|tramada|multiuso|adhesiva|doble faz)\\b", "Cinta Adhesiva"),
            regla("^removedor\\b", "Diluyente"),
            regla("^(?:poxilina|adhesivo)\\b", "Adhesivo"),
            regla("^(?:felpas?|topes?)\\b", "Herraje"),
            regla("^(?:mascara|anteojos)\\b.*\\b(?:3m|proteccion|seguridad)\\b", "Protección Personal"),
            regla("^(?:bolsa de residuos|trapeador|sopapa|ventosa sopapa|destapa)\\b", ARTICULO_DE_LIMPIEZA),
            regla("^(?:bateria de cocina|juego de (?:sartenes|ollas)|set (?:de )?ollas|panquequera|sarten|cacerola|wok|olla a presion"
                    + "|olla de presion|cubetera|sacacorchos|decantador|secaplatos|escurreplatos|escurridor)\\b", BAZAR),
            regla("^espiga\\b", "Accesorio de Caño"));

    private static final List<Regla> POR_RUTA_Y_NOMBRE = List.of(
            regla("textil bano \\| .*\\b(?:tapete|piso|alfombra)\\b", "Alfombra"),
            regla("textil bano \\| .*\\b(?:toallas?|toallon)\\b", "Toalla"),
            regla("textil bano \\| .*\\bcortina\\b", "Cortina"),
            regla("textil bano \\| .*\\b(?:dispens(?:er|ador)|dosificador|jabonera|porta|set|accesorios?|vaso)\\b", ACCESORIO_DE_BANIO),
            regla("juguetes para bebes|higiene y cuidado del bebe|alimentacion y lactancia \\|", ARTICULO_DE_BEBE),
            regla("butacas \\| ", ARTICULO_DE_BEBE),
            regla("(?:articulos de oficina \\||otros utiles \\||lapiceras lapices y marcadores \\||artistica y pintura \\|)(?!.*(?:billetes|apoya ?pies|protector de esquinas))", LIBRERIA),
            regla("jarras y botellas \\| botella", "Termo y Botella"),
            regla("bazar y cocina \\||utensilios de cocina \\|", BAZAR),
            regla("funcional pilates y yoga|fitness accesorios \\|(?!.*(?:radar|varia|pedales))", ACCESORIO_DE_FITNESS),
            regla("manicuria y pedicuria \\|", CategoriasPartidas.CUIDADO_PERSONAL),
            regla("masajeadores \\||botiquin \\|", "Salud"),
            regla("instrumentos musicales para chicos \\||juegos de (?:ingenio|salon|mesa)|juegos didacticos \\||vehiculos montables", JUGUETE),
            regla("juegos inflables \\|", "Inflable"),
            regla("limpieza y mantenimiento de piletas \\|", "Accesorio de Pileta"),
            regla("almacenamiento y organizacion \\|", "Organización"),
            regla("protectores para colchones y sommiers \\|", "Ropa de Cama"),
            regla("perros|gatos", MASCOTA),
            regla("aberturas \\|", "Ventana"),
            regla("motocicletas accesorios \\| casco", "Accesorio de Auto"));

    private static final Set<String> DESTINOS = Stream.concat(POR_NOMBRE.stream(), POR_RUTA_Y_NOMBRE.stream())
            .map(Regla::destino)
            .collect(Collectors.toUnmodifiableSet());

    private RescateDeOtros() {
    }

    public static String aplicar(String categoria, String nombre, String ruta, Product producto) {
        if (!OTROS.equals(categoria)) return categoria;
        String texto = limpiar(nombre);
        String conRuta = limpiar(ruta) + " | " + texto;
        String rescatada = primera(POR_NOMBRE, texto, primera(POR_RUTA_Y_NOMBRE, conRuta, categoria));
        if (!OTROS.equals(rescatada)) return esRescatable(producto) ? rescatada : categoria;
        String deObraOHogar = RescateDeObraYHogar.aplicar(texto);
        return esDeObraOHogar(producto) || deObraOHogar.equals(producto.categoria()) ? deObraOHogar : categoria;
    }

    private static boolean esRescatable(Product producto) {
        return esDeObraOHogar(producto)
                || producto.categoria() != null && DESTINOS.contains(producto.categoria());
    }

    private static boolean esDeObraOHogar(Product producto) {
        return producto.rubro() != null && RUBROS.contains(producto.rubro());
    }

    private static String primera(List<Regla> reglas, String texto, String porDefecto) {
        return reglas.stream().filter(r -> r.patron().matcher(texto).find()).map(Regla::destino).findFirst().orElse(porDefecto);
    }

    private static String limpiar(String texto) {
        return NO_ALNUM.matcher(AccentStripper.strip(StringUtils.defaultString(texto).toLowerCase())).replaceAll(" ").trim();
    }

    private static Regla regla(String patron, String destino) {
        return new Regla(Pattern.compile(patron), destino);
    }
}

package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.regex.Pattern;

public final class ReubicacionPorNombre {

    private static final String MUEBLE = "Mueble";
    private static final String PLACARD = "Placard";
    private static final String MESA = "Mesa";
    private static final String SILLA = "Silla";
    private static final String SILLON = "Sillón";
    private static final String CAMA = "Cama";
    private static final String RESPALDO = "Respaldo";
    private static final String ESCRITORIO = "Escritorio";
    private static final String ESTANTERIA = "Estantería";
    private static final String MUEBLE_DE_EXTERIOR = "Mueble de Exterior";
    private static final String OTROS = "Otros";
    private static final String HERRAJE = "Herraje";
    private static final String BEBE = "Artículo de Bebé";

    private static final String ILUMINACION = "Iluminación";
    private static final String BATERIA_DE_AUTO = "Batería de Auto";
    private static final String ACCESORIO_DE_PINTURA = "Accesorio de Pintura";
    private static final String HERRAMIENTA_MANUAL = "Herramienta Manual";
    private static final String ACCESORIO_DE_HERRAMIENTA = "Accesorio de Herramienta";
    private static final String VINILO = "Vinilo Decorativo";
    private static final String HERRAMIENTA_ELECTRICA = "Herramienta Eléctrica";
    private static final String PILA = "Pila";
    private static final String PINTURA = "Pintura";
    private static final String LIMPIEZA = "Artículo de Limpieza";
    private static final String REVESTIMIENTO = "Revestimiento";
    private static final String PLACA_DECORATIVA = "Placa Decorativa";
    private static final String ACCESORIO_DE_PILETA = "Accesorio de Pileta";

    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern PREFIJO_DE_VENTA = Pattern.compile("^(?:(?:combo|set|kit|pack|juego|conjunto|completo|de|x[0-9]*|[0-9]+) )+");
    private static final Pattern NOMBRE_DE_JARDIN = Pattern.compile("\\b(?:jardin|exterior)\\b");

    private static final String LIDER_ASIENTO = "^(?:sillas?|banquetas?|taburetes?|banquitos?)\\b";
    private static final String LIDER_SILLON = "^(?:sillon(?:es)?|sofas?|puffs?|poufs?)\\b";
    private static final String LIDER_CAMA = "^(?:camas?|cunas?|cuchetas?|box|sommiers?)\\b";
    private static final String LIDER_RESPALDO = "^respaldos?\\b";
    private static final String LIDER_ESCRITORIO = "^(?:mesa )?escritorio\\b";

    private record Regla(String origen, Pattern patron, String destino) {
    }

    private static final String DE_ROMPECABEZAS = "^(?!.*\\b(?:libro|organizador|tapete|piso|pizarra|tablero|tetris|encastres?|didactico|logicos|pachwork|meme|alfombra|goma eva)\\b).*\\b(?:rompecabezas?|rompecablezas|puzzles?)\\b";

    private static final List<Regla> REGLAS = List.of(
            regla("Juego de Mesa", DE_ROMPECABEZAS, JuegosYLibrosSubcategoryResolver.ROMPECABEZAS),
            regla("Juguete", DE_ROMPECABEZAS, JuegosYLibrosSubcategoryResolver.ROMPECABEZAS),
            regla(MESA, LIDER_ASIENTO, SILLA),
            regla(MESA, LIDER_SILLON, SILLON),
            regla(MESA, LIDER_ESCRITORIO, ESCRITORIO),
            regla(MESA, "\\bmini ?futbol\\b|\\bmetegol\\b", "Juego de Mesa"),
            regla(MESA, "^organizador\\b.*\\bvajillero\\b", MUEBLE),
            regla(MESA, "^(?:estanterias?|repisas?|organizador(?:es)?)\\b", ESTANTERIA),
            regla(MESA, "^(?:rack|panel (?:rack|tv|de tv|para tv)|mesa (?:de |para )?tv|mueble|modular|biblioteca|librero)\\b", MUEBLE),
            regla(MESA, "^(?:bahiut|bahut|cristalero|vajillero|aparador|buffet|mesadas?)\\b", MUEBLE),
            regla(MESA, "^(?:mesas? de (?:luz|noche)|mesitas? de (?:luz|noche))\\b", MUEBLE),
            regla(MUEBLE, "^(?:placards?|roperos?)\\b", PLACARD),
            regla(MUEBLE, LIDER_ASIENTO, SILLA),
            regla(MUEBLE, LIDER_SILLON, SILLON),
            regla(MUEBLE, "^mesas? (?:ratona|centro|de centro|auxiliar|de comedor|lateral)\\b", MESA),
            regla(MUEBLE, "^(?:comedor|cocina) mesa\\b", MESA),
            regla(MUEBLE, "^fregaderos?\\b", "Bacha"),
            regla(MUEBLE, "^esquinero (?:de )?escritorio\\b", ESCRITORIO),
            regla(MUEBLE, "^baulera\\b.*\\bplacard\\b", PLACARD),
            regla(MUEBLE, "^esquinero\\b.*\\b(?:pana|chenille|lino|[234] cuerpos)\\b", SILLON),
            regla(MUEBLE, "^(?:esquinero|rinconero)\\b.*\\b(?:angulo|acero|pino|tapacanto)\\b", HERRAJE),
            regla(MUEBLE, LIDER_CAMA, CAMA),
            regla(MUEBLE, LIDER_RESPALDO, RESPALDO),
            regla(PLACARD, "^patas?\\b", HERRAJE),
            regla(PLACARD, "^cunas?\\b", BEBE),
            regla(PLACARD, LIDER_CAMA, CAMA),
            regla(PLACARD, "^colchon(?:es)?\\b", "Colchón"),
            regla(PLACARD, LIDER_RESPALDO, RESPALDO),
            regla(PLACARD, LIDER_ESCRITORIO, ESCRITORIO),
            regla(PLACARD, "^(?:mesas? de (?:luz|noche)|mesitas?|comodas?|chif+on+ier|sifonier|cajoneras?)\\b", MUEBLE),
            regla(PLACARD, "^(?:zapater[oa]s?|botineros?|bibliotecas?|muebles? (?:de )?cocina)\\b", MUEBLE),
            regla(OTROS, "^mesadas?\\b", MUEBLE),
            regla(MUEBLE_DE_EXTERIOR, "^bancos?\\b.*\\babdominal(?:es)?\\b", "Equipamiento Deportivo"),
            regla(MUEBLE_DE_EXTERIOR, "^bancos? de descarga\\b", "Juguete"),
            regla(MUEBLE_DE_EXTERIOR, "^bancos?\\b.*\\bwork\\b", "Caja de Herramientas"),
            regla(SILLON, "\\b(?:huevito|boo?ster|isofix|rodifix|maxi cosi|butaca .*(?:bebesit|infanti)|butaca (?:de seguridad|para auto|de auto)|base (?:para|de) auto)\\b",
                    BEBE),
            regla(ILUMINACION, "^(?:llave (?:de luz|tecla|armada|tomacorriente)|llave tecla|teclas?|interruptor(?:es)?|tomacorrientes?|tomasimple|toma (?:simple|doble|y|tomacorriente|binorma|electrica|corriente|universal)"
                    + "|modulo (?:tomacorriente|toma|punto|interruptor)|tapa ciega|bastidor|dimmer)\\b", "Llave de Luz"),
            regla(BATERIA_DE_AUTO, "\\b(?:a23|a27|aa|aaa|pilas?|alarma|ups|apc)\\b", PILA),
            regla(BATERIA_DE_AUTO, "^arrancador motores\\b", "Líquido Automotor"),
            regla(BATERIA_DE_AUTO, "^(?!.*\\b(?:auto|moto|arrancador)\\b)(?:cargador|bateria)\\b.*\\b(?:ion|li|litio|18v|20v|gal|gba|jdfcp[0-9]*)\\b",
                    ACCESORIO_DE_HERRAMIENTA),
            regla(BATERIA_DE_AUTO, "^(?:cargador|arrancador|cables?)\\b", "Herramienta de Auto"),
            regla("Herramienta de Auto", "^bateria para vehiculo\\b", BATERIA_DE_AUTO),
            regla("Caja y Canasto", "^estanterias?\\b", ESTANTERIA),
            regla(PINTURA, "^pastinas?\\b", "Pastina"),
            regla(ACCESORIO_DE_PINTURA, "^lijas?\\b", "Lija"),
            regla(ACCESORIO_DE_PINTURA, "^(?:masilla|enduido)\\b", "Enduido"),
            regla(ACCESORIO_DE_PINTURA, "^(?!.*\\b(?:rodillos?|pinceles|pincel|brochas?|bandeja|cinta|stencil|abridor|revolvedor)\\b)"
                    + "(?:pintura|esmalte|entonador|tinta|fondo|convertidor|antioxido|primer|fijador|sellador|aerosol|latex|barniz|protector (?:acrilico|satinado)"
                    + "|piscinas|base solvente|hidroplastificante|plastificante|plastificador|recubrimiento|cielos rasos|foresta|recublock)\\b", PINTURA),
            regla(VINILO, "\\b(?:reproductor|victrola|tocadiscos|tornamesa|placa (?:de )?vinilo)\\b", "TV y Audio"),
            regla(VINILO, "^cartel(?:es)?\\b", "Seguridad Vial"),
            regla(VINILO, "^burletes?\\b", HERRAJE),
            regla(HERRAMIENTA_MANUAL, "^(?:[a-z0-9]+ )?(?:taladro|atornillador|talad)\\b(?!.*\\bmanual\\b)", "Taladro"),
            regla(HERRAMIENTA_MANUAL, "^(?!.*(?:\\baislad[oa]\\b|\\b1000 ?v\\b))(?:llave (?:crique|de impacto|impacto)|engrampadora|clavadora|remachadora|martillo|pistola calafatera|destornillador)"
                    + "\\b.*\\b(?:neumatic[oa]|inalambric[oa]|brushless|electric[oa]|[0-9]+v)\\b", HERRAMIENTA_ELECTRICA),
            regla(HERRAMIENTA_MANUAL, "^(?:nivel laser|minitorno|multicortadora|arenadora|aparejo|cepillo electrico|sierra de mano circular|kit de destornillador electrico(?!.*1000))\\b",
                    HERRAMIENTA_ELECTRICA),
            regla(ACCESORIO_DE_HERRAMIENTA, "^disyuntor\\b", "Térmica"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^cartel(?:es)?\\b", "Seguridad Vial"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^tomacorriente\\b|^toma binorma\\b", "Llave de Luz"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:toma industrial|ficha (?:movil|empotrar|superficie))\\b", "Ficha y Prolongador"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:aparejo|pluma guinche|elevador|llave (?:de )?impacto|llave percutora|llave de trinquete inalambrica|destornillador paneles|engrampadora|chipeadora|fresadora|cepilladora|cepillo electrico)\\b", HERRAMIENTA_ELECTRICA),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:crique|criquet)\\b", "Herramienta de Auto"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^escalera\\b", "Escalera"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:anteojos?|protector auditivo|delantal|mascarilla)\\b", "Protección Personal"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^guantes?\\b", "Guante de Trabajo"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:lijas?|papel de lija)\\b", "Lija"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^gabinete estanco\\b", "Caja Eléctrica"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:bolso porta herramientas|banco (?:de trabajo|porta herramientas)|mesa banco de trabajo|armario metalico porta|tablero porta|gabinete para talleres|caja gabinete|panel ranurado)\\b", "Caja de Herramientas"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:cinta metrica|morsa|prensas?|hacha|sacabocados|arco de sierra|cuchara de albanil)\\b", HERRAMIENTA_MANUAL),
            regla(ACCESORIO_DE_HERRAMIENTA, "^cable acero\\b", "Fijación"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^aceite\\b", "Lubricante"),
            regla(ACCESORIO_DE_HERRAMIENTA, "^(?:tapa ciega|llave de luz)\\b", "Llave de Luz"),
            regla("Accesorio de Caño", "^(?:diafragma|termocupla)\\b", CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO),
            regla(REVESTIMIENTO, "^revestimiento para maderas\\b", PINTURA),
            regla(PLACA_DECORATIVA, "^(?:hidroesmalte|aerosol|protector para pisos)\\b", PINTURA),
            regla(PLACA_DECORATIVA, "^(?:cepillo|limpiador)\\b", LIMPIEZA),
            regla(PLACA_DECORATIVA, "^punta\\b", ACCESORIO_DE_HERRAMIENTA),
            regla("Organización", "^limpiador\\b", LIMPIEZA),
            regla("Tierra y Fertilizante", "^insecticida para maderas\\b", PINTURA),
            regla(ACCESORIO_DE_PILETA, "^pintura\\b", PINTURA),
            regla(ACCESORIO_DE_PILETA, "^diluyente\\b", "Diluyente"),
            regla("Escobilla de Auto", "^escobilla (?:multiuso|plastica sanitaria|con tapa|de bano|inodoro|sanitaria)\\b", LIMPIEZA),
            regla("Seguridad Vial", "^botiquin\\b(?!.*\\b(?:auxilios|organizadora|bolso|elementos)\\b)", "Accesorio de Baño"),
            regla("Pelota", "\\b(?:perros?|gatos?)\\b", "Accesorio para Mascota"),
            regla(CategoriasPartidas.HIGIENE_PERSONAL, "^tijeras?\\b", CategoriasPartidas.CUIDADO_PERSONAL));

    private static final Pattern LIDER_DE_DEPOSITO = Pattern.compile("^(?:armario|deposito|galpon|baul)\\b");

    private static final Pattern HOJA_DE_PANTALONES_Y_CALZAS = Pattern.compile("pantalones-calzas$");
    private static final Pattern RUTA_DE_MUJER = Pattern.compile("\\bmujer\\b");
    private static final Pattern NOMBRE_DE_CALZA = Pattern.compile("\\b(?:calzas?|leggings?|tights?)\\b");
    private static final Pattern NOMBRE_DE_PANTALON = Pattern.compile("\\b(?:pantalon(?:es)?|fleece|french terry|woven|windrunner|cargo)\\b");

    private ReubicacionPorNombre() {
    }

    public static String aplicar(String categoria, String nombre, String ruta) {
        String texto = NO_ALNUM.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll(" ").trim();
        String sinPrefijo = PREFIJO_DE_VENTA.matcher(texto).replaceFirst("");
        if (esDepositoDeJardin(categoria, sinPrefijo, ruta)) return "Depósito de Jardín";
        if (esPantalonEntreCalzas(categoria, texto, ruta)) return "Pantalón";
        return REGLAS.stream()
                .filter(r -> r.origen().equals(categoria) && r.patron().matcher(sinPrefijo).find())
                .map(Regla::destino)
                .findFirst()
                .orElse(categoria);
    }

    private static boolean esDepositoDeJardin(String categoria, String texto, String ruta) {
        return PLACARD.equals(categoria) && LIDER_DE_DEPOSITO.matcher(texto).find()
                && (AmbienteDeMuebles.esRutaDeAfuera(ruta) || NOMBRE_DE_JARDIN.matcher(texto).find());
    }

    private static boolean esPantalonEntreCalzas(String categoria, String texto, String ruta) {
        if (!"Calza".equals(categoria) || ruta == null || NOMBRE_DE_CALZA.matcher(texto).find()) return false;
        String enMinuscula = ruta.toLowerCase();
        return HOJA_DE_PANTALONES_Y_CALZAS.matcher(enMinuscula).find()
                && (NOMBRE_DE_PANTALON.matcher(texto).find() || !RUTA_DE_MUJER.matcher(enMinuscula).find());
    }

    private static Regla regla(String origen, String patron, String destino) {
        return new Regla(origen, Pattern.compile(patron), destino);
    }
}

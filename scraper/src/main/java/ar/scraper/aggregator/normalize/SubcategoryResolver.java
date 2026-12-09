package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.aggregator.text.AccentStripper;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.apache.commons.lang3.StringUtils;

@Component
public class SubcategoryResolver {

    private final HardwareSubcategoryResolver hardware = new HardwareSubcategoryResolver();
    private static final List<LeadingNounRules> POR_SUSTANTIVO = List.of(ElectroSubcategoryResolver.REGLAS,
        HogarSubcategoryResolver.REGLAS, CamaSubcategoryResolver.REGLAS, HerramientaSubcategoryResolver.REGLAS,
        BicicletaSubcategoryResolver.REGLAS, GrandesElectroSubcategoryResolver.REGLAS);

    private static final Map<String, List<String[]>> SUBCATEG_TIER1;
    static {
        SUBCATEG_TIER1 = new LinkedHashMap<>();
        SUBCATEG_TIER1.put("Gorro", Arrays.<String[]>asList(
            new String[]{"natación",   "natacion", "swimming", "swim cap", "pileta"},
            new String[]{"ski",        "ski", "snowboard", "snowboarding", "nieve"},
            new String[]{"invierno"}
        ));
        SUBCATEG_TIER1.put("Malla", Arrays.<String[]>asList(
            new String[]{"bikini",     "bikini", "triangulo", "triangular"},
            new String[]{"entera",     "one piece", "entera", "enteriza"},
            new String[]{"tankini",    "tankini"}
        ));
        SUBCATEG_TIER1.put("Short", Arrays.<String[]>asList(
            new String[]{"natación",   "natacion", "bano", "swim"},
            new String[]{"cargo",      "cargo"},
            new String[]{"gym",        "gym", "training", "entrenamiento", "fitness"}
        ));
        SUBCATEG_TIER1.put("Campera", Arrays.<String[]>asList(
            new String[]{"outdoor",      "hiking", "trekking", "montana", "outdoor", "trail"},
            new String[]{"running",      "running", "runner"},
            new String[]{"polar",        "polar", "fleece"},
            new String[]{"rompevientos", "rompevientos", "cortavientos", "cortaviento", "wind"}
        ));
        SUBCATEG_TIER1.put("Conjunto", Arrays.<String[]>asList(
            new String[]{"deportivo",  "deportivo", "gym", "training", "entrenamiento",
                                       "running", "fitness", "sport"},
            new String[]{"interior",   "interior", "intimo", "lenceria"},
            new String[]{"baño",       "bano", "swim", "natacion"}
        ));
        SUBCATEG_TIER1.put("Calza", Arrays.<String[]>asList(
            new String[]{"running",    "running", "runner"},
            new String[]{"ciclista",   "ciclista", "cycling", "ciclismo"},
            new String[]{"térmica",    "termica"}
        ));
        SUBCATEG_TIER1.put("Musculosa", Arrays.<String[]>asList(
            new String[]{"compresión", "compression", "compresion"},
            new String[]{"deportiva",  "deportiva", "gym", "training", "entrenamiento", "fitness", "sport"}
        ));
        SUBCATEG_TIER1.put("Calzoncillos", Arrays.<String[]>asList(
            new String[]{"boxer",  "boxer"},
            new String[]{"slip",   "slip"},
            new String[]{"brief",  "brief"}
        ));
        SUBCATEG_TIER1.put("Bombacha", Arrays.<String[]>asList(
            new String[]{"tanga",     "tanga"},
            new String[]{"colaless",  "colaless", "cola less"},
            new String[]{"vedetina",  "vedetina"},
            new String[]{"culotte",   "culotte"}
        ));
        SUBCATEG_TIER1.put("Corpino", Arrays.<String[]>asList(
            new String[]{"deportivo",   "deportivo", "training", "gym", "sport", "fitness"},
            new String[]{"push-up",     "push up", "pushup", "push-up"},
            new String[]{"triangular",  "triangular", "triangulo"},
            new String[]{"bralette",    "bralette"}
        ));
        SUBCATEG_TIER1.put("Toalla", Arrays.<String[]>asList(
            new String[]{"Bata", "bata", "batas"}
        ));
        SUBCATEG_TIER1.put("Medias", Arrays.<String[]>asList(
            new String[]{"invisibles", "invisible", "invisibles"},
            new String[]{"soquete",    "soquete", "soquetes"},
            new String[]{"caña alta",  "cana alta"},
            new String[]{"caña baja",  "cana baja"},
            new String[]{"deportivas",  "deportivas", "sport", "running"},
            new String[]{"compresión",  "compresion"},
            new String[]{"tobilleras",  "tobilleras", "tobillo"}
        ));
        SUBCATEG_TIER1.put("Buzo", Arrays.<String[]>asList(
            new String[]{"hoodie",  "hoodie", "capucha", "canguro"}
        ));
        SUBCATEG_TIER1.put("Bolso", Arrays.<String[]>asList(
            new String[]{"tote",      "tote"},
            new String[]{"cartera",   "mano", "cartera"},
            new String[]{"mensajero", "mensajero", "crossbody"}
        ));
        SUBCATEG_TIER1.put("Mochila", Arrays.<String[]>asList(
            new String[]{"trekking",  "trekking", "hiking", "outdoor"},
            new String[]{"deportiva", "deportiva", "gym", "sport"},
            new String[]{"notebook",  "notebook", "laptop", "portanotebook"}
        ));

        SUBCATEG_TIER1.put("Almacenamiento", Arrays.<String[]>asList(
            new String[]{"nvme",      "nvme", "m.2"},
            new String[]{"ssd",       "ssd"},
            new String[]{"hdd",       "hdd", "rigido", "duro"},
            new String[]{"pendrive",  "pendrive"},
            new String[]{"microsd",   "microsd", "micro sd", "sd"}
        ));
        SUBCATEG_TIER1.put("Cable", Arrays.<String[]>asList(
            new String[]{"video",   "hdmi", "displayport", "display port", "vga", "dvi"},
            new String[]{"usb",     "usb"},
            new String[]{"poder",   "power", "alimentacion", "poder"}
        ));
        SUBCATEG_TIER1.put("Impresión", Arrays.<String[]>asList(
            new String[]{"impresora", "impresora", "multifuncion"},
            new String[]{"toner",     "toner"},
            new String[]{"tinta",     "tinta", "cartucho"}
        ));
        SUBCATEG_TIER1.put("Cooler", Arrays.<String[]>asList(
            new String[]{"líquida",  "water", "aio", "liquida", "watercooling"},
            new String[]{"gabinete", "gabinete", "case"},
            new String[]{"pasta",    "grasa", "pasta"}
        ));
        SUBCATEG_TIER1.put("Fuente", Arrays.<String[]>asList(
            new String[]{"modular",  "modular"},
            new String[]{"80 plus",  "plus", "bronze", "gold", "platinum"}
        ));
        SUBCATEG_TIER1.put("Teclado", Arrays.<String[]>asList(
            new String[]{"mecánico",     "mecanico", "mechanical"},
            new String[]{"inalámbrico",  "inalambrico", "wireless", "bluetooth"},
            new String[]{"gamer",        "gamer", "gaming"}
        ));
        SUBCATEG_TIER1.put("Mouse", Arrays.<String[]>asList(
            new String[]{"inalámbrico", "inalambrico", "wireless", "bluetooth"},
            new String[]{"gamer",       "gamer", "gaming"}
        ));
        SUBCATEG_TIER1.put("Monitor", Arrays.<String[]>asList(
            new String[]{"curvo",   "curvo", "curved"},
            new String[]{"gaming",  "gaming", "gamer", "144hz", "165hz", "240hz"},
            new String[]{"4k",      "4k", "uhd", "qhd"}
        ));
        SUBCATEG_TIER1.put("Notebook", Arrays.<String[]>asList(
            new String[]{"gamer",   "gamer", "gaming"},
            new String[]{"oficina", "oficina", "business"}
        ));
        SUBCATEG_TIER1.put("Reloj", Arrays.<String[]>asList(
            new String[]{"smartwatch", "smartwatch", "smart", "inteligente"},
            new String[]{"deportivo",  "deportivo", "running", "gps"}
        ));
        SUBCATEG_TIER1.put("Cámara", Arrays.<String[]>asList(
            new String[]{"exterior",  "exterior"},
            new String[]{"interior",  "interior"},
            new String[]{"wifi",      "wifi", "ip"}
        ));
        SUBCATEG_TIER1.put("Paleta", Arrays.<String[]>asList(
            new String[]{"ping pong", "ping", "pong", "tenis de mesa"}
        ));

        SUBCATEG_TIER1.put("Remera", Arrays.<String[]>asList(
            new String[]{"compresión",  "compression", "compresion"},
            new String[]{"deportiva",   "deportiva", "gym", "training", "entrenamiento", "dri-fit"},
            new String[]{"manga larga", "larga"},
            new String[]{"oversize",    "oversize", "oversized", "boxy", "remeron"},
            new String[]{"estampada",   "estampada", "print", "estampado"}
        ));
        SUBCATEG_TIER1.put("Camisa", Arrays.<String[]>asList(
            new String[]{"lino",     "lino"},
            new String[]{"cuadros",  "cuadros", "flannel", "lumberjack", "checked"},
            new String[]{"oxford",   "oxford", "chambray"},
            new String[]{"denim",    "denim", "jean"}
        ));
        SUBCATEG_TIER1.put("Jean", Arrays.<String[]>asList(
            new String[]{"cargo",   "cargo"},
            new String[]{"mom",     "mom"},
            new String[]{"skinny",  "skinny", "chupin"},
            new String[]{"recto",   "recto", "straight"}
        ));
        SUBCATEG_TIER1.put("Pantalón", Arrays.<String[]>asList(
            new String[]{"cargo",   "cargo"},
            new String[]{"vestir",  "vestir", "sastrero", "sastre"},
            new String[]{"jogger",  "jogger", "joggers"},
            new String[]{"lino",    "lino"}
        ));
        SUBCATEG_TIER1.put("Gorra", Arrays.<String[]>asList(
            new String[]{"trucker",  "trucker"},
            new String[]{"snapback", "snapback"},
            new String[]{"visera",   "visera"}
        ));
        SUBCATEG_TIER1.put("TCG", Arrays.<String[]>asList(
            new String[]{"pokemon",     "pokemon"},
            new String[]{"dragon ball", "dragon ball"},
            new String[]{"magic",       "magic the gathering", "magic:", "mtg"},
            new String[]{"yu-gi-oh",    "yu-gi-oh", "yu-gi-oh!", "yugioh", "yu gi oh"},
            new String[]{"one piece",   "one piece"},
            new String[]{"lorcana",     "lorcana"},
            new String[]{"digimon",     "digimon"}
        ));
        SUBCATEG_TIER1.put("Vestido", Arrays.<String[]>asList(
            new String[]{"largo",  "largo", "maxi"},
            new String[]{"corto",  "corto", "mini"},
            new String[]{"fiesta", "fiesta", "noche"}
        ));
        SUBCATEG_TIER1.put("Libro", Arrays.<String[]>asList(
            new String[]{"Manga", "manga", "mangas", "ivrea", "kanzenban", "databook", "tomo", "ovni", "kemuri",
                                  "dandadan", "one piece", "blue lock", "captain tsubasa", "cardcaptor sakura",
                                  "frieren", "fullmetal alchemist", "demon slayer", "yu yu hakusho", "inio asano",
                                  "the legend of zelda 03:"}
        ));
        SUBCATEG_TIER1.put("Perfume", Arrays.<String[]>asList(
            new String[]{"Extracto",         "extrait", "extracto"},
            new String[]{"Eau de Parfum",    "eau de parfum", "edp", "parfum"},
            new String[]{"Eau de Toilette",  "eau de toilette", "edt"},
            new String[]{"Body Splash",      "body splash", "body mist", "splash"},
            new String[]{"Colonia",          "colonia", "eau de cologne"}
        ));
        SUBCATEG_TIER1.put("Maquillaje", Arrays.<String[]>asList(
            new String[]{"Labios", "labial", "labiales", "pintalabios", "lip", "gloss", "brillo", "delineador de labios"},
            new String[]{"Uñas",   "esmalte", "esmaltes", "unas", "semipermanente"},
            new String[]{"Ojos",   "rimel", "mascara", "pestanas", "delineador", "sombra", "sombras", "cejas", "ojos"},
            new String[]{"Rostro", "base", "corrector", "iluminador", "rubor", "polvo", "polvos", "bronzer", "primer", "rostro", "facial"}
        ));
        SUBCATEG_TIER1.put("Cuidado de la Piel", Arrays.<String[]>asList(
            new String[]{"Protector Solar", "protector solar", "bloqueador", "bronceador", "autobronceante", "fps"},
            new String[]{"Corporal",        "corporal", "cuerpo", "manos", "pies"},
            new String[]{"Facial",          "facial", "rostro", "cara", "ojos", "serum", "micelar", "contorno", "labial"}
        ));
        SUBCATEG_TIER1.put("Cuidado del Cabello", Arrays.<String[]>asList(
            new String[]{"Tintura",        "tintura", "tinte", "coloracion", "decolorante", "oxidante", "matizador"},
            new String[]{"Shampoo",        "shampoo", "champu"},
            new String[]{"Acondicionador", "acondicionador", "enjuague"},
            new String[]{"Tratamiento",    "mascara", "mascarilla", "tratamiento", "ampolla", "ampollas", "keratina", "botox", "peinar"}
        ));
        SUBCATEG_TIER1.put("Silla", Arrays.<String[]>asList(
            new String[]{"gamer",    "gamer", "gamers", "gaming", "throne"},
            new String[]{"oficina",  "oficina", "ergonomica", "ergonomico", "ejecutiva", "ejecutivo", "escritorio", "operativa",
                                     "operativo", "giratoria", "presidente", "gerencial", "mesh", "neumatica", "secretarial", "pc"},
            new String[]{"infantil", "bebe", "bebes", "bebesit", "infantil", "infantiles", "infanti", "nino", "ninos", "nina", "ninas",
                                     "montessori", "comer", "maxi cosi", "high chair", "booster"},
            new String[]{"exterior", "jardin", "exterior", "outdoor", "outdoors", "playa", "camping", "reposera", "director", "pesca",
                                     "pescador", "rattan", "ratan", "textileno", "outzen", "keter"},
            new String[]{"comedor",  "comedor", "cocina", "eames", "eams", "tulip", "banqueta", "banquetas", "banquito", "taburete",
                                     "taburetes", "stool", "bar", "mecedora", "desayunadora", "barra", "comedor/jardin"},
            new String[]{"exterior", "plegable", "plegables"},
            new String[]{"comedor",  "plastica", "plastico", "plasticas", "plasticos", "polipropileno", "pp", "madera", "maderas",
                                     "tapizada", "tapizadas", "tapizado", "tapizados", "apilable", "apilables", "nordica", "nordicas",
                                     "tolix", "eucalipto", "pino", "haya", "metal", "acero", "aluminio", "1 cuerpo", "1 plaza",
                                     "1 persona", "sillas"}
        ));
        SUBCATEG_TIER1.put("Botines", Arrays.<String[]>asList(
            new String[]{"futsal",  "futsal", "papi", "salon", "ic"},
            new String[]{"campo",   "campo", "fg", "cesped"}
        ));
    }

    private static final Set<String> SIN_DEPORTE_BELLEZA = Set.of("Maquillaje", "Cuidado de la Piel", "Cuidado del Cabello");

    private static final List<String[]> SUBCATEG_TIER2 = Arrays.<String[]>asList(
        new String[]{"natación",   "natacion", "swimming", "swim cap"},
        new String[]{"hockey",     "hockey"},
        new String[]{"fútbol",     "futbol", "football"},
        new String[]{"pádel",      "padel"},
        new String[]{"tenis",      "tenis", "tennis"},
        new String[]{"running",    "running", "runner"},
        new String[]{"vóley",      "voley", "volleyball"},
        new String[]{"básquet",    "basket", "basketball", "basquet"},
        new String[]{"handball",   "handball"},
        new String[]{"golf",       "golf"},
        new String[]{"ciclismo",      "ciclismo", "cycling"},
        new String[]{"escalada",      "escalada", "climbing"},
        new String[]{"snowboarding",  "snowboard", "snowboarding"}
    );

    static final Set<String> TECNOLOGIA_SIN_DEPORTE;
    static {
        TECNOLOGIA_SIN_DEPORTE = Set.of("CPU", "Motherboard", "RAM", "GPU", "Auricular", "PC", "Gabinete",
            "Almacenamiento", "Networking", "Cable", "Impresión", "Cooler", "Fuente", "Teclado", "Mouse", "Monitor",
            "Notebook", "Joystick", "Cámara", "Videojuego", "Combo de Actualización", "Silla",
            "TV y Audio", "Micrófono", "Tablet", "Webcam", "Consola", "Mini PC", "UPS", "Soporte Monitor",
            "Escritorio", "Accesorio Gaming");
    }

    private static boolean sinDeporte(String categoria) {
        return "Perfume".equals(categoria) || "TCG".equals(categoria) || "LEGO".equals(categoria)
            || SIN_DEPORTE_BELLEZA.contains(categoria) || TECNOLOGIA_SIN_DEPORTE.contains(categoria);
    }

    public Set<String> subsPosibles(String categoria) {
        Set<String> subs = new TreeSet<>();
        subs.addAll(hardware.subs(categoria));
        subs.addAll(GamingReglas.subs(categoria));
        if (NetworkingReglas.handles(categoria)) subs.addAll(NetworkingReglas.subs());
        if (MousepadReglas.handles(categoria)) subs.addAll(MousepadReglas.subs());
        subs.addAll(SubsPorNombre.subs(categoria));
        if (RelojReglas.handles(categoria)) {
            subs.add(RelojReglas.MALLA);
            subs.add(RelojReglas.ANALOGICO);
        }
        if (EscritorioReglas.handles(categoria)) subs.addAll(EscritorioReglas.subs());
        for (LeadingNounRules reglas : POR_SUSTANTIVO) subs.addAll(reglas.subs(categoria));
        if (CategoriasPartidas.ACCESORIO_DE_CELULAR.equals(categoria)) {
            Arrays.stream(SUB_CELULAR).map(fila -> fila[0]).forEach(subs::add);
            subs.add("Batería Externa");
        }
        if (CategoriasPartidas.INSUMO_DE_IMPRESION.equals(categoria)) subs.addAll(SUBS_DE_INSUMO);
        if ("Celular".equals(categoria)) {
            Arrays.stream(SUB_CELULAR).map(fila -> fila[0]).forEach(subs::add);
            subs.addAll(List.of("Batería Externa", "Smartphone"));
        }
        if ("Accesorio Apple".equals(categoria)) {
            Arrays.stream(SUB_ACCESORIO_APPLE).map(fila -> fila[0]).forEach(subs::add);
        }
        SUBCATEG_TIER1.getOrDefault(categoria, List.of()).forEach(entrada -> subs.add(entrada[0]));
        if (!sinDeporte(categoria)) SUBCATEG_TIER2.forEach(entrada -> subs.add(entrada[0]));
        return subs;
    }

    public String resolver(String nombre, String categoria) {
        if (StringUtils.isBlank(nombre) || categoria == null) return "";
        String n = " " + normalizarAcentos(nombre) + " ";

        if (CategoriasPartidas.esDestino(categoria)) return subDeCategoriaPartida(nombre, categoria, n);
        if (hardware.handles(categoria)) return hardware.resolver(categoria, nombre);
        if (GamingReglas.handles(categoria)) return GamingReglas.sub(categoria, nombre);
        if (NetworkingReglas.handles(categoria)) return NetworkingReglas.sub(nombre);
        if (MousepadReglas.handles(categoria)) return MousepadReglas.sub(nombre);
        if (SubsPorNombre.handles(categoria)) {
            String sub = SubsPorNombre.sub(categoria, nombre);
            if (!sub.isEmpty()) return sub;
        }
        if (RelojReglas.handles(categoria) && RelojReglas.esMalla(nombre)) return RelojReglas.MALLA;
        if (EscritorioReglas.handles(categoria)) return EscritorioReglas.sub(nombre);
        for (LeadingNounRules reglas : POR_SUSTANTIVO) {
            if (reglas.handles(categoria)) return reglas.resolver(categoria, nombre);
        }
        if ("Celular".equals(categoria)) return subDeCelular(n);
        if ("Accesorio Apple".equals(categoria)) return subDeAccesorioApple(n);

        List<String[]> tier1 = SUBCATEG_TIER1.get(categoria);
        if (tier1 != null) {
            for (String[] entry : tier1) {
                if (entry.length == 1) {
                    return entry[0];
                }
                for (int i = 1; i < entry.length; i++) {
                    if (n.contains(" " + entry[i] + " ")) {
                        return entry[0];
                    }
                }
            }
        }

        if (RelojReglas.handles(categoria)) return RelojReglas.analogico(nombre);

        if ("Juguete".equals(categoria) && n.contains(" funko")) return "";

        if (sinDeporte(categoria)) return "";

        String catNorm = normalizarAcentos(categoria);
        for (String[] entry : SUBCATEG_TIER2) {
            String subcat = entry[0];
            if ("running".equals(subcat) && catNorm.contains("running")) continue;
            for (int i = 1; i < entry.length; i++) {
                if (n.contains(" " + entry[i] + " ")) {
                    return subcat;
                }
            }
        }

        return "";
    }

    private static final String[][] SUB_CELULAR = {
        {"Repuesto", " boton ", " tapa trasera ", " puerto de carga ", " bandeja ", " repuesto ", " kit de reparacion ", " modulo "},
        {"Funda", " funda ", " fundas ", " case ", " carcasa ", " carcasas ", " estuche ", " cover ", " bumper ", " forro "},
        {"Protector", " protector ", " protectores ", " vidrio ", " templado ", " film ", " mica ", " hidrogel "},
        {"Cargador", " cargador ", " cargadores ", " fuente ", " fuentes ", " adaptador ", " power bank ", " powerbank ", " bateria externa ", " bateria portatil ", " external battery ", " portable charger ", " base de carga "},
        {"Cable", " cable ", " cables "},
        {"Soporte", " soporte ", " soportes ", " holder ", " pop socket ", " popsocket ", " grip ", " anillo ", " tripode ", " palo selfie ", " ventosa "}
    };
    private static final java.util.regex.Pattern SENAL_DE_TELEFONO = java.util.regex.Pattern.compile(
        " (?:celular|celulares|smartphone|smartphones|iphone|galaxy [asmzf]\\d{1,3}|galaxy z|moto [ge]\\d*|redmi|poco|5g|4g)\\b| galaxy xcover|\\d+ ?gb ");

    private static final java.util.regex.Pattern POWER_BANK = java.util.regex.Pattern.compile(
        " (?:power ?banks?|baterias? externas?|bateria portatil|external batter(?:y|ies)|portable charger)(?![a-z0-9])| cargador(?:es)? portatil(?![a-z0-9])|[0-9] ?mah(?![a-z0-9])");

    private static final Set<String> SUBS_DE_INSUMO = Set.of("tinta", "toner", "filamento");

    private String subDeCategoriaPartida(String nombre, String categoria, String n) {
        if (CategoriasPartidas.ACCESORIO_DE_CELULAR.equals(categoria)) return subDeCelular(n);
        if (CategoriasPartidas.INSUMO_DE_IMPRESION.equals(categoria)) {
            String sub = resolver(nombre, "Impresión");
            return SUBS_DE_INSUMO.contains(sub) ? sub : "";
        }
        return "";
    }

    private static String subDeCelular(String n) {
        String mejor = "";
        int posicion = Integer.MAX_VALUE;
        for (String[] sub : SUB_CELULAR) {
            for (int i = 1; i < sub.length; i++) {
                int at = n.indexOf(sub[i]);
                if (at >= 0 && at < posicion) { posicion = at; mejor = sub[0]; }
            }
        }
        if ("Cargador".equals(mejor) && POWER_BANK.matcher(n).find()) return "Batería Externa";
        if (!mejor.isEmpty()) return mejor;
        return SENAL_DE_TELEFONO.matcher(n).find() ? "Smartphone" : "";
    }

    private static final String[][] SUB_ACCESORIO_APPLE = {
        {"iPad", " ipad ", " apple pencil "},
        {"MacBook", " macbook ", " imac ", " para mac "},
        {"AirPods", " airpods ", " earpods "},
        {"Apple Watch", " apple watch "}
    };

    private static String subDeAccesorioApple(String n) {
        String mejor = "";
        int posicion = Integer.MAX_VALUE;
        for (String[] sub : SUB_ACCESORIO_APPLE) {
            for (int i = 1; i < sub.length; i++) {
                int at = n.indexOf(sub[i]);
                if (at >= 0 && at < posicion) { posicion = at; mejor = sub[0]; }
            }
        }
        java.util.regex.Matcher caja = EcosistemaAppleClassifier.CAJA_DE_RELOJ.matcher(n);
        if (caja.find() && caja.start() < posicion) mejor = "Apple Watch";
        return mejor;
    }

    private String normalizarAcentos(String s) {
        return AccentStripper.strip(s.toLowerCase());
    }
}

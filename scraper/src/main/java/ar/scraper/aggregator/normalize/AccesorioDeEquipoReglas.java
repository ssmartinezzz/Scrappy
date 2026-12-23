package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.regex.Pattern;

final class AccesorioDeEquipoReglas {

    private AccesorioDeEquipoReglas() {}

    private static final String VENTA = "(?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*";

    private record Regla(String categoria, Pattern patron) {
        static Regla de(String categoria, String regex) {
            return new Regla(categoria, Pattern.compile(regex));
        }
    }

    private record Contexto(Pattern patron, List<Regla> reglas) {
        static Contexto de(String regex, Regla... reglas) {
            return new Contexto(Pattern.compile(regex), List.of(reglas));
        }
    }

    private static final String NOTEBOOK = "(?:notebook|laptop|netbook|macbook|chromebook|computadora portatil)";

    private static final String VENTA_KIT = "(?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*";
    private static final String MARCA = "(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) ";
    private static final String LIDER = "^ " + VENTA + "(?:" + MARCA + ")?";
    private static final String SIN_RED = "^(?!.* (?:wifi|bluetooth|wireless) )";
    private static final String DE_PC = "(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete) )";

    private static final List<Contexto> CONTEXTOS = List.of(
        Contexto.de(" (?:e reader|ereader|kobo|kindle|boox|e ink) ", Regla.de("Otros", "^")),
        Contexto.de(NOTEBOOK,
            Regla.de("Librería", "(?:^ " + VENTA + "(?:cuadernos?|journal|diarios?|libretas?) | (?:cuaderno|hojas rayadas|lined pages|espiralado|spiral notebook) )"),
            Regla.de("Celular", "^ " + VENTA + "soportes? (?=.* celulares? )"),
            Regla.de("Mesa", "^ " + VENTA + "mesas? "),
            Regla.de("Soporte Laptop", "^ " + VENTA + "(?:soportes?|bases?|coolers?|enfriador(?:es)?|elevador(?:es)?|stands?|brazos?|apoya|accesorio para montar) "),
            Regla.de("Mochila", "^ " + VENTA + "(?:fundas?|bolsos?|morral(?:es)?|maletin(?:es)?|sleeves?|mochilas?|portanotebooks?|porta notebooks?) "),
            Regla.de("Otros", "^ " + VENTA + "(?:cargador(?:es)?|fuentes?|caddy|cepillo|limpiador) "),
            Regla.de("TV y Audio", LIDER + "(?:altavoces|parlantes?|bocinas?) "),
            Regla.de("Auricular", LIDER + "(?:auriculares?|headsets?) "),
            Regla.de("Cable", SIN_RED + LIDER.substring(1) + "(?:hubs?|adaptador(?:es)?|convertidor(?:es)?|docks?|docking) "),
            Regla.de("Almacenamiento", LIDER + "(?:discos?|ssd|hdd) "),
            Regla.de("Monitor", LIDER + "monitor(?:es)? "),
            Regla.de("Mouse", LIDER + "(?:mouses?|ratones|raton) "),
            Regla.de("Teclado", LIDER + "(?:teclados?|(?:combo|kit) (?:de )?(?:teclado|mouse)) "),
            Regla.de("Micrófono", LIDER + "microfonos? "),
            Regla.de("Mochila", "^ " + VENTA + MARCA + "(?:fundas?|mochilas?|bolsos?|maletin(?:es)?|sleeves?) ")),
        Contexto.de(" portatiles ", Regla.de("Soporte Laptop", "^ " + VENTA + "(?:soportes?|bases?) ")),
        Contexto.de(" (?:tablets?|tabletas?|ipad|galaxy tab) ",
            Regla.de("Otros", "^ " + VENTA + "(?:accesorios?|cepillo|limpiador|bases?|atril|(?:tablets?|tabletas?) (?:grafica|de dibujo|digitalizadora|de escritura|escritura|dibujo)) "),
            Regla.de("Joystick", "^ " + VENTA + "joysticks? "),
            Regla.de("Teclado", "^ " + VENTA + "(?:teclados? |(?:fundas?|estuches?|cases?|covers?) (?=.* teclados? ))"),
            Regla.de("Otros", "^ " + VENTA + "(?:fundas?|estuches?|cases?|covers?|forros?|protectors?|protectores|vidrios?|templados?|films?|micas?"
                    + "|lapiz|lapices|stylus|pencil|soportes?|tripode|holder|cargador(?:es)?|cables?|adaptador(?:es)?) "),
            Regla.de("Tablet", "^ " + VENTA + "tabletas? (?=.* (?:android|pulgadas) )"),
            Regla.de("Tablet", "^(?!.* (?:didactica|pizarra magica|de juguete) ) " + VENTA + "tablets? ")),
        Contexto.de(" (?:microfonos?|mic) ",
            Regla.de("Webcam", "^(?! " + VENTA + "microfonos? )(?=.* (?:webcams?|camaras? web|web cams?) )"),
            Regla.de("TV y Audio", "^ " + VENTA + "(?:bocinas?|parlantes?|altavoces) "),
            Regla.de("Otros", "^ " + VENTA + "(?:soportes?|brazos?|pies?|clamps?|filtros?|accesorios?|receptors?|arana|pipetas?) ")),
        Contexto.de(" (?:organos?|pianos?|sintetizador(?:es)?|yamaha|casio) ",
            Regla.de("Otros", "^(?=.* (?:teclados?|keyboards?|pianos? electronico) )(?=.* (?:yamaha|casio|musical|musicales|sintetizador|pianos?|organos?) )"
                    + "(?!.* (?:gamer|gaming|mouse|mecanico|pc|rgb|inalambrico|keycaps|infantil|bebe|didactico|didactica|animalitos|koala) )")),
        Contexto.de(" fuentes? ",
            Regla.de("Iluminación", "^ " + VENTA_KIT + "(?:philips )?hue "),
            Regla.de("Networking", "^ " + VENTA_KIT + "fuentes? (?=.* (?:poe|ubiquiti) )"),
            Regla.de("Iluminación", "^ " + VENTA_KIT + "fuentes? (?:de alimentacion )?(?=.* (?:switching|led|12v|24v|48v|dimerizable|dali|riel|regulada|cctv|1ah|800ma) )"
                    + "(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete|usb|pd) )"),
            Regla.de("Celular", "^ " + VENTA_KIT + "fuentes? (?:de alimentacion )?(?=.* (?:cargador|puertos? usb|pd port) )" + DE_PC),
            Regla.de("Accesorio para Mascota", "^ " + VENTA_KIT + "bebederos? "),
            Regla.de("TV y Audio", "^ " + VENTA_KIT + "amplificador(?:es)? ")),
        Contexto.de(" (?:argb|rgb) ",
            Regla.de("Otros", "^ " + VENTA + "(?:controladoras? (?!.* (?:led|luces|tiras?) )|accesorios? (?=.* underglow ))")),
        Contexto.de(" pc ",
            Regla.de("Herramienta Manual", "^ " + VENTA + "(?:kit|set) (?:de )?herramientas? ")),
        Contexto.de(" gabinetes? ",
            Regla.de("Otros", "^ " + VENTA + "(?:pedal(?:es)?|pedaleras?|amplificador(?:es)?|bafles?) "),
            Regla.de("Cooler", "^(?!.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) ) "
                    + VENTA + "coolers? (?:para|p|de) (?:el )?gabinetes? "),
            Regla.de("Cooler", "^(?!.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) ) "
                    + VENTA + "(?:cooler )?(?:ventiladores|ventilador|fans|fan) ")),
        Contexto.de(" i[3579] ",
            Regla.de("Pequeño Electrodoméstico", "^ " + VENTA + "(?:recortadoras?|afeitadoras?|cortadoras?) "),
            Regla.de("Reloj", "^ " + VENTA + "(?:smart ?watch|reloj(?:es)?) "),
            Regla.de("PC", "^ " + VENTA + "(?:dell |lenovo |hp )?(?:all in one|optiplex|thinkcentre|elitedesk|prodesk) ")),
        Contexto.de(" (?:procesador|procesadora|multiprocesadora) ",
            Regla.de("Repuesto de Electrodoméstico", "^ " + VENTA + "(?:accesorios?|amasador(?:es)?|repuestos?) "),
            Regla.de("Pequeño Electrodoméstico", "^ " + VENTA + "(?:procesadora|multiprocesadora|procesador (?:de alimentos|liliana)) ")),
        Contexto.de(" (?:streaming|streamer|google tv|android tv|tv box) ",
            Regla.de("TV y Audio", "^ " + VENTA + "(?:convertidor(?:es)?|conversor(?:es)?|reproductor(?:es)?|tv box) ")),
        Contexto.de(" (?:antiadherentes?|teflon) ",
            Regla.de("Bazar", "^ " + VENTA_KIT + "(?:laminas?|tapetes?|bandejas?|muffin) ")),
        Contexto.de(" (?:ssd|hdd|nvme|discos?|carry disk) ",
            Regla.de("Cable", "^ " + VENTA + "(?:carry disk|gavetas? (?:sata|pcie|usb)|carcasas? (?:de |para )?discos?|caja ssd) "),
            Regla.de("Otros", "^ " + VENTA + "fundas? (?=.* ssd )")),
        Contexto.de(" (?:holder|icue link|nautilus) ",
            Regla.de("Otros", "^ " + VENTA + "(?:vertical graphics card holder|conectores|modulo pantalla) ")),
        Contexto.de(" (?:moldes?|tazas? medidoras?) ",
            Regla.de("Bazar", "^ " + VENTA_KIT + "(?:moldes? (?:budineras?|tortera|de silicona)|tazas? medidoras?) ")));

    static String categoria(TextoClasificable texto) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(texto.crudo().toLowerCase()) + " ");
        for (Contexto contexto : CONTEXTOS) {
            if (!contexto.patron().matcher(t).find()) continue;
            for (Regla regla : contexto.reglas()) {
                if (regla.patron().matcher(t).find()) return regla.categoria();
            }
        }
        return "";
    }
}

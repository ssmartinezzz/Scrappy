package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The accessories that carry the name of the device they are for ("Funda para Tablet 7", "Base para Notebook", "Soporte para
 * Micrófono") and the devices that only mention a microphone ("Webcam Full HD con Micrófono"): by the noun that leads the name they
 * are not a Tablet, Notebook or Micrófono. The first rule whose context and noun both match answers with a category that already
 * exists; {@code ""} when none does. V147 and V148 repeat every regex below as the same text over the same tokens (the name lower-cased,
 * accent-folded, every run of non [a-z0-9] one space, space-padded); a change here needs the same change there. V148 added the
 * musical keyboards, the non-PC "fuentes", the notebook peripherals that lead with their own noun, and the tablets a notebook rule read.
 */
final class AccesorioDeEquipoReglas {

    private AccesorioDeEquipoReglas() {}

    /** Sale words that may open a name before the noun. */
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

    /** Sale words of the V148 rules: those also open a name with a kit or a combo. */
    private static final String VENTA_KIT = "(?:(?:pack|set|kit|combo|nuevo|mini|outlet|x|x[0-9]+|[0-9]+) )*";
    /** The makers whose accessories lead the name with the brand ("Tucano Mochila", "Dehuka Adaptador"). */
    private static final String MARCA = "(?:dehuka|tucano|macally|tecknet|genius|netmak|tp link) ";
    private static final String LIDER = "^ " + VENTA + "(?:" + MARCA + ")?";
    /** A wireless adapter is a network card, which the networking rules already place. */
    private static final String SIN_RED = "^(?!.* (?:wifi|bluetooth|wireless) )";
    /** What a power supply for a PC says; a name that carries one is a real PSU whatever else it mentions. */
    private static final String DE_PC = "(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete) )";

    private static final List<Contexto> CONTEXTOS = List.of(
        // An e-reader (or its cover or remote) is no tablet whether or not the name says "tablet".
        Contexto.de(" (?:e reader|ereader|kobo|kindle|boox|e ink) ", Regla.de("Otros", "^")),
        // A notebook stand, sleeve or charger is not a notebook; a stationery notebook ("Super Mario Notebook A5") is a Librería.
        Contexto.de(NOTEBOOK,
            Regla.de("Librería", "(?:^ " + VENTA + "(?:cuadernos?|journal|diarios?|libretas?) | (?:cuaderno|hojas rayadas|lined pages|espiralado|spiral notebook) )"),
            Regla.de("Celular", "^ " + VENTA + "soportes? (?=.* celulares? )"),
            Regla.de("Mesa", "^ " + VENTA + "mesas? "),
            Regla.de("Soporte Laptop", "^ " + VENTA + "(?:soportes?|bases?|coolers?|enfriador(?:es)?|elevador(?:es)?|stands?|brazos?|apoya|accesorio para montar) "),
            Regla.de("Mochila", "^ " + VENTA + "(?:fundas?|bolsos?|morral(?:es)?|maletin(?:es)?|sleeves?|mochilas?|portanotebooks?|porta notebooks?) "),
            Regla.de("Otros", "^ " + VENTA + "(?:cargador(?:es)?|fuentes?|caddy|cepillo|limpiador) "),
            // The peripherals that only say "notebook" for what they plug into; a brand may open the name before the noun.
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
        // What is sold for a tablet has no shelf of its own (it is not a phone accessory either) and falls to Otros, where the classifier
        // already puts what it cannot place; a keyboard case is a Teclado, as for the iPad.
        Contexto.de(" (?:tablets?|tabletas?|ipad|galaxy tab) ",
            Regla.de("Otros", "^ " + VENTA + "(?:accesorios?|cepillo|limpiador|bases?|atril|(?:tablets?|tabletas?) (?:grafica|de dibujo|digitalizadora|de escritura|escritura|dibujo)) "),
            Regla.de("Joystick", "^ " + VENTA + "joysticks? "),
            Regla.de("Teclado", "^ " + VENTA + "(?:teclados? |(?:fundas?|estuches?|cases?|covers?) (?=.* teclados? ))"),
            Regla.de("Otros", "^ " + VENTA + "(?:fundas?|estuches?|cases?|covers?|forros?|protectors?|protectores|vidrios?|templados?|films?|micas?"
                    + "|lapiz|lapices|stylus|pencil|soportes?|tripode|holder|cargador(?:es)?|cables?|adaptador(?:es)?) "),
            // "Tableta Digital 4GB RAM Android" is a tablet; the plain keyword tier only knows the word "tablet" and would read the RAM.
            Regla.de("Tablet", "^ " + VENTA + "tabletas? (?=.* (?:android|pulgadas) )"),
            // A name that leads with "Tablet" is one, whatever its storage or screen says to the notebook rule ("128GB SSD 11 Pulgadas").
            Regla.de("Tablet", "^(?!.* (?:didactica|pizarra magica|de juguete) ) " + VENTA + "tablets? ")),
        // A webcam, a speaker or a stand that names its microphone is not a microphone.
        Contexto.de(" (?:microfonos?|mic) ",
            Regla.de("Webcam", "^(?! " + VENTA + "microfonos? )(?=.* (?:webcams?|camaras? web|web cams?) )"),
            Regla.de("TV y Audio", "^ " + VENTA + "(?:bocinas?|parlantes?|altavoces) "),
            Regla.de("Otros", "^ " + VENTA + "(?:soportes?|brazos?|pies?|clamps?|filtros?|accesorios?|receptors?|arana|pipetas?) ")),
        // A musical keyboard (or its stand) is no PC keyboard; musical instruments already live in Otros.
        Contexto.de(" (?:organos?|pianos?|sintetizador(?:es)?|yamaha|casio) ",
            Regla.de("Otros", "^(?=.* (?:teclados?|keyboards?|pianos? electronico) )(?=.* (?:yamaha|casio|musical|musicales|sintetizador|pianos?|organos?) )"
                    + "(?!.* (?:gamer|gaming|mouse|mecanico|pc|rgb|inalambrico|keycaps|infantil|bebe|didactico|didactica|animalitos|koala) )")),
        // A power supply that is not for a PC: LED and CCTV drivers, chargers, PoE injectors; a bowl, an amplifier, a pet fountain.
        Contexto.de(" fuentes? ",
            Regla.de("Iluminación", "^ " + VENTA_KIT + "(?:philips )?hue "),
            Regla.de("Networking", "^ " + VENTA_KIT + "fuentes? (?=.* (?:poe|ubiquiti) )"),
            Regla.de("Iluminación", "^ " + VENTA_KIT + "fuentes? (?:de alimentacion )?(?=.* (?:switching|led|12v|24v|48v|dimerizable|dali|riel|regulada|cctv|1ah|800ma) )"
                    + "(?!.* (?:atx|pc|gamer|gaming|modular|80 plus|bronze|gold|platinum|sfx|certificada|psu|gabinete|usb|pd) )"),
            Regla.de("Celular", "^ " + VENTA_KIT + "fuentes? (?:de alimentacion )?(?=.* (?:cargador|puertos? usb|pd port) )" + DE_PC),
            Regla.de("Accesorio para Mascota", "^ " + VENTA_KIT + "bebederos? "),
            Regla.de("TV y Audio", "^ " + VENTA_KIT + "amplificador(?:es)? ")),
        Contexto.de(" gabinete ",
            Regla.de("Cooler", "^(?!.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) ) "
                    + VENTA + "(?:cooler )?(?:ventiladores|ventilador|fans|fan) ")),
        // Baking moulds and measuring cups the kitchen family did not claim ("Moldes de Playa" is a toy, a putty tray a tool).
        Contexto.de(" (?:moldes?|tazas? medidoras?) ",
            Regla.de("Bazar", "^ " + VENTA_KIT + "(?:moldes? (?:budineras?|tortera|de silicona)|tazas? medidoras?) ")));

    /** The category the leading noun says the name is, or {@code ""}: the name stays with the rules after this one. */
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

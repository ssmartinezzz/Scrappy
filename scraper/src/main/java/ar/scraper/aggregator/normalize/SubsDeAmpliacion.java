package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class SubsDeAmpliacion {

    private SubsDeAmpliacion() {}

    private record Regla(String sub, Pattern patron) {}

    private static Regla r(String sub, String re) {
        return new Regla(sub, Pattern.compile(re));
    }

    private static final String CAMARA = "^(?! (?:(?:pack|kit|x|[0-9]+) )*(?:funda|estuche|colgante|mango|correa|cargador|bateria|baterias|tarjeta|sensor|soporte|tripode|cable|adaptador|filtro|protector|carcasa|mochila|dron|gps|lente|memoria|micro|nvr|dvr|barra|controlador|interruptor|cerradura|smart|mascara|snorkel) )(?!.* (?:mic|flow|luna|link|selfie|stick|palo) )";
    private static final String CABLE = "^(?! (?:repuesto|kit de reparacion) )";

    private static final Map<String, List<Regla>> POR_CATEGORIA = Map.of(
        "Cámara", List.of(
            r("Instantánea", CAMARA + "(?=.* (?:instantanea|instantaneas|instax|polaroid|descartable) )"),
            r("Digital y Fotográfica", CAMARA + "(?=.* (?:digital|mirrorless|reflex|dslr|cybershot|pixpro|fotografica|fotos|analogica|compacta|eos|coolpix|lumix) )(?!.* (?:accion|seguridad|vigilancia) )"),
            r("Acción y 360", CAMARA + "(?=.* (?:accion|deportiva|gopro|go pro|insta ?360|sjcam|osmo|360|action) )(?!.* (?:seguridad|vigilancia) )"),
            r("Seguridad", CAMARA + "(?=.* (?:seguridad|vigilancia|ptz|cctv|bullet|wyze|blink|ezviz|tapo|hikvision|dahua|domo|tvl|ip) )")),
        "Cable", List.of(
            r("video", CABLE + "(?=.* (?:video|vga|hdmi|displayport|dvi) )"),
            r("Cable de Red", CABLE + "(?=.* (?:utp|cat ?[0-9]+[a-z]?|rj ?45|patch ?cord|ethernet|de red|lan) )"),
            r("audio", CABLE + "(?=.* (?:plug|xlr|rca|canon|jack|trs|guitarra|microfono|microfonos|auxiliar|aux|optico|toslink|balanceado|instrumentos?|western|interpedal|speakon) )"),
            r("poder", CABLE + "(?=.* (?:corriente|alimentacion|molex|(?:24|8|6|4) pines?|12v|12vhpwr|auto electrico|tipo 2|extension|psu) )"),
            r("Interno de PC", CABLE + "(?=.* (?:sata|riser|pcie|pci e|ide) )"),
            r("Tipo C y Lightning", CABLE + "(?=.* (?:lightning|tipo c|type c|usb c|micro usb|carga|cargador) )")));

    static boolean handles(String categoria) {
        return POR_CATEGORIA.containsKey(categoria);
    }

    static Set<String> subs(String categoria) {
        return POR_CATEGORIA.getOrDefault(categoria, List.of()).stream().map(Regla::sub).collect(Collectors.toUnmodifiableSet());
    }

    static String sub(String categoria, String nombre) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
        for (Regla regla : POR_CATEGORIA.get(categoria)) {
            if (regla.patron().matcher(t).find()) return regla.sub();
        }
        return "";
    }
}

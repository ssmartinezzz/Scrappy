package ar.scraper.aggregator.normalize;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class ObjetosPropiosReglas {

    static final String MATE = "Mate";
    static final String VALIJA = "Valija";
    static final String CASCO = "Casco";
    static final String DOCK = "Dock y Hub";
    static final Set<String> CATEGORIAS = Set.of(MATE, VALIJA, CASCO, DOCK);

    private static final String VENTA = "^ (?:(?:preventa|outlet|kit|set|combo|pack|juego|completo|big|lata|de|x|x?[0-9]+) +)*";

    private record Regla(String categoria, Pattern lider, Pattern veto) {

        boolean aplica(String nombre) {
            return lider.matcher(nombre).find() && !veto.matcher(nombre).find();
        }
    }

    private static final List<Regla> REGLAS = List.of(
            regla(MATE, VENTA + "(?:mates?|bombillas?|yerber[ao]s?|mater[ao]s?|porta ?mates?|despolvillador(?:es)?"
                            + "|(?:bolso|canasta|morral|porta ?termo) mater[ao]s?)\\b",
                    "\\b(?:led|filamento|e27|e14|gu10|calida|fria|lampara|pintura|esmalte|labial|adhesivo)\\b"),
            regla(VALIJA, VENTA + "(?:valijas?|maletas?|carry[ -]on|trolley)\\b",
                    "\\b(?:juguete|juliana|frozen|infantil|maquillaje|belleza|doctora?|lunchera|autos?|vehiculos|herramientas|creaciones|arte|moto)\\b"),
            regla(CASCO, VENTA + "cascos?\\b",
                    "\\b(?:seguridad|arnes|libus|rugby|gilbert|box|boxeo|dribbling|hockey|acril|juguete|proteccion(?:es)?|guantes)\\b"),
            regla(DOCK, "^ (?:[^ ]+ ){0,3}(?:docking|dock|hub|multipuerto|estacion (?:de )?acoplamiento|concentrador usb)\\b"
                            + ".*\\b(?:usb|hdmi|thunderbolt|tipo[ -]c|type[ -]c|displayport|d-port|puertos|multipuerto|[0-9]+ en 1|[0-9]+-1)\\b"
                            + "|^ (?:[^ ]+ ){0,2}(?:usb|hdmi|usb-c) (?:docking|dock|hub)\\b"
                            + "|^ (?:dell |apple )?adaptador\\b.*\\b(?:hub|multipuerto|(?:[4-9]|1[0-9])[ -]en[ -]1)\\b"
                            + "|^ (?:hub|docking) (?:lenovo|dell|adaptador)\\b",
                    "^ (?:monitor|notebook|mouse|joystick|gabinete|zapatilla|teclado|soporte|cargador|cable|controladora|sistema|power|switch)\\b"
                            + "|\\b(?:discos?|hdd|a ethernet|clonacion|smart|aqara|tapo|smarthings|inteligente|argb|pwm|icue|joycon|nintendo|(?<!con )switch|ps[345]|playstation|xbox"
                            + "|consolas?|rog|deck|drone|joystick|controller|casco|corriente|enchufe|viaje)\\b"));

    private ObjetosPropiosReglas() {}

    static String categoria(TextoClasificable texto) {
        String nombre = texto.normalizado();
        return REGLAS.stream().filter(r -> r.aplica(nombre)).map(Regla::categoria).findFirst().orElse("");
    }

    private static Regla regla(String categoria, String lider, String veto) {
        return new Regla(categoria, Pattern.compile(lider), Pattern.compile(veto));
    }
}

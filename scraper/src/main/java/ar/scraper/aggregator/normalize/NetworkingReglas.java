package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.regex.Pattern;

final class NetworkingReglas {

    private NetworkingReglas() {}

    private static final String PREFIJO = "(?:(?:pack|kit|combo|set|x|de|outlet|[0-9]+) )*";

    static final String NOMBRA_RED = "^(?=.* mesh )(?=.* (?:wi ?fi|deco|router|tp link|tplink|access point) )"
            + "| (?:extensor|extensores) (?:de )?(?:wi ?fi|red|senal|rango) ";

    static final String SENAL_DE_CABLE = " (?:cable de red|cables de red|patch cord|patchcord|patchcords|patch cable|utp|ftp|sftp|sstp"
            + "|rj ?45|cat ?[5-8][ae]?|categoria [5-8][ae]?|ethernet|lan|keystone) ";

    static final String NO_ES_DE_RED = " (?:hdmi|displayport|display port|vga|dvi|rj ?11|rj ?9|coaxial|audio|rca) ";

    static final String CONCENTRADOR = " (?:[0-9]+ en 1|[0-9]+ in 1|multipuerto|multiport|dock|docking) |^ (?:adaptador )?hub ";

    private static final String CONVERSION = " (?:usb|type c|thunderbolt)(?: [a-z0-9]+){0,4} (?:a|to) (?:gigabit |giga )?(?:ethernet|rj ?45|lan|red) ";

    private static final Pattern P_NOMBRA_RED = Pattern.compile(NOMBRA_RED);
    private static final Pattern P_SENAL_DE_CABLE = Pattern.compile(SENAL_DE_CABLE);
    private static final Pattern P_NO_ES_DE_RED = Pattern.compile(NO_ES_DE_RED);
    private static final Pattern P_CONCENTRADOR = Pattern.compile(CONCENTRADOR);

    static final String[][] SUBS = {
        {"Conector", "^ " + PREFIJO + "(?:ficha|fichas|conector|conectores|plug|plugs|jack|jacks|keystone|modulo keystone|acoplador|acopladores) "},
        {"Cable de Red", "^(?!.*" + CONVERSION + ") " + PREFIJO + "(?:cable|cables|patch cord|patchcord|patchcords|utp) "},
        {"Placa y Adaptador", "^ " + PREFIJO + "(?:placa|placas|adaptador|adaptadores|tarjeta de red) "},
        {"Mesh", " (?:deco|velop|eero|orbi) |^(?:(?! (?:one|easy) mesh ).)* mesh "},
        {"Access Point", " (?:access point|accesspoint|ap[0-9]*|cpe[0-9]*|eap[0-9]+[a-z]*|nanostation|nanobeam|powerbeam|power beam) "},
        {"Repetidor", " (?:repetidor|repetidores|extensor|extensores|range extender|wifi extender|wi fi extender) "},
        {"Router", " (?:router|routers|modem|modems|xpon|gpon) "},
        {"Switch", "^(?!.* hub ).* (?:switch|switches|fortiswitch) "},
        {"Placa y Adaptador", " (?:placa|placas|adaptador|adaptadores|adapter|dongle|receptor|nic|tarjeta de red) "},
    };

    private record Regla(String sub, Pattern patron) {}

    private static final List<Regla> REGLAS = java.util.Arrays.stream(SUBS).map(f -> new Regla(f[0], Pattern.compile(f[1]))).toList();

    static boolean handles(String categoria) {
        return "Networking".equals(categoria);
    }

    static java.util.Set<String> subs() {
        return REGLAS.stream().map(Regla::sub).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    static String sub(String nombre) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
        for (Regla r : REGLAS) {
            if (r.patron().matcher(t).find()) return r.sub();
        }
        return "";
    }

    static boolean nombraRed(TextoClasificable texto) {
        if (!texto.contiene("mesh") && !texto.contiene("extensor")) return false;
        return P_NOMBRA_RED.matcher(GamingReglas.tokens(texto.normalizado())).find();
    }

    static boolean esCableOConector(TextoClasificable texto) {
        String t = GamingReglas.tokens(texto.normalizado());
        return P_SENAL_DE_CABLE.matcher(t).find() && !P_NO_ES_DE_RED.matcher(t).find() && !P_CONCENTRADOR.matcher(t).find();
    }
}

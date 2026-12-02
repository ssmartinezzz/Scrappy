package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Subs of twelve categories read from the name's alphanumeric tokens ("Mouse-Pad XL" is " mouse pad xl "): the first rule of the
 * category that matches wins, {@code ""} when none does (Teclado, Mouse and Cooler then fall back to the keyword tier of
 * {@link SubcategoryResolver}). V146, V147 and V148 repeat every regex below as the same text over the same tokens; a change here
 * needs the same change there. Impresión only answers for what the keyword tier cannot see (a 3D printer or its
 * supplies); the plain printer, toner and ink subs stay in {@link SubcategoryResolver}.
 */
final class SubsPorNombre {

    private SubsPorNombre() {}

    private record Regla(String sub, Pattern patron) {}

    private static Regla r(String sub, String re) {
        return new Regla(sub, Pattern.compile(re));
    }

    /** Sale words that may open a name before the noun. */
    private static final String VENTA = "(?:(?:pack|kit|combo|set|reacondicionado|recarga|x|[0-9]+) )*";
    /** Opens the Cooler rules that read a CPU cooler or a fan: not paste, a pad, a mount or a stranger that only names the maker. */
    private static final String COOLER_SIN_ACCESORIO = "^(?!.* (?:pasta|grasa|pad|pads|thermal|termica|bracket|soporte|alfombra|mouse|teclado|riser|combo|cables) )";
    private static final String MARCA_3D = "(?:creality|bambu ?lab|bambulab|anycubic|elegoo|artillery|flashforge|sovol|qidi|prusa|snapmaker)";

    private static final Map<String, List<Regla>> POR_CATEGORIA = Map.ofEntries(
        Map.entry("Gabinete", List.of(
            r("Con fuente", "^(?!.* (?:s|sin|solo|sfx) (?:fuente|psu) )(?=.* (?:fuente|psu|[0-9]{3,4} ?w) )"),
            r("Panorámico", " (?:panoramic[oa]?s?|panorama|pano|pecera|dual chamber|doble camara|vista|view) "),
            r("Mini / Micro", "^(?!.* (?:teclado|keyboard) )(?=.* (?:mini itx|itx|micro atx|matx|m atx|mini tower|mini|micro) )"),
            r("Full Tower", " (?:full tower|e atx|eatx) "),
            r("Airflow / Mesh", " (?:mesh|airflow) "))),
        // Resolution, highest first: a "1080p/30 720p/60" webcam is Full HD. The last two rules are models whose spec is a fact.
        Map.entry("Webcam", List.of(
            r("4k", " (?:4k|uhd|ultra hd|2160p) "),
            r("2k", " (?:2k|qhd|1440p|2592x1944) "),
            r("full hd", " (?:fhd|full hd|1080p|1080) "),
            r("hd", " (?:hd|720p) "),
            r("full hd", " (?:c920s?|c922|brio (?:100|300|500)|streamcam) "),
            r("hd", " (?:c270|c505) "))),
        // Supplies by the leading noun (a name that leads with filament or resin is not a printer), then the printer, then the
        // supplies named by their material anywhere ("Creality PLA 500g"), then a maker + model with no noun ("Creality K1 Max").
        Map.entry("Impresión", List.of(
            r("filamento", "^ " + VENTA + "(?:filamentos?|resinas?|pla|petg|abs|tpu|ecofila) "),
            r("impresora 3d", " (?:impresoras? 3d|3d printers?) "),
            r("filamento", " (?:pla|petg|tpu) "),
            r("impresora 3d", "^ " + MARCA_3D + " (?:ender|k1|k2|sparkx|kobra|photon|mars|saturn|neptune|centauri|a1|p1[sp]|p2s|x1c?|h2[sdc]) "))),
        // The noun first wins over the one after it: a pencil case "with lápices" is a Cartuchera.
        Map.entry("Librería", List.of(
            r("Cartuchera", " (?:cartucheras?|canoplas?) "),
            r("Carpeta", " (?:carpetas?|biblioratos?) "),
            r("Cuaderno", " (?:cuadernos?|cuadernillos?|libretas?|libretitas?|anotador(?:es)?|blocks?|abc) "),
            r("Agenda", " (?:agendas?|planners?|planificador(?:es)?) "),
            r("Arte", " (?:temperas?|acuarelas?|pinceles|pincel|pinturas?|plastilinas?|masa para modelar|arte|scrapbook) "),
            r("Marcador y Lápiz", " (?:marcador(?:es)?|resaltador(?:es)?|lapiz|lapices|ecolapices|lapiceras?|boligrafos?|biromes?|fibras?|fibrones?|microfibras?|crayones?|(?:set|caja|estuche) (?:de )?colores) "))),
        // How it connects or what it is, in this order: a wireless lavalier is a Corbatero, a USB condenser is a USB (the plug decides how
        // it is used); a model whose type is a fact stands for the word. XLR-only microphones that do not say condenser or dynamic stay empty.
        Map.entry("Micrófono", List.of(
            r("Corbatero", " (?:corbater(?:o|a|os|as)?|lavalier|lapel|solapa) "),
            r("Inalámbrico", " (?:inalambric[oa]s?|inalmabrico|wireless|uhf|vhf|bluetooth|dji mic|mic mini|hollyland lark|tx) "),
            r("USB", " (?:usb|type c|tipo c|yeti|snowball|quadcast|solocast|seiren|wave 3|wave neo|carnyx) "),
            r("Condensador", " (?:condensador(?:es)?|condenser|at2020|at2035|bm ?800) "),
            r("Dinámico", " (?:dinamic[oa]s?|sm ?57|sm ?58|sm7db?|wave dx) "))),
        // A UPS first ("UPS Estabilizador" has the battery); a surge protector or a power strip names neither and stays empty.
        Map.entry("UPS", List.of(
            r("UPS", "^(?! bateria)(?=.* (?:ups|no break|apc (?:back|easy|connect)|(?:trv|lyonn) (?:neo|ctb)) )"),
            r("Estabilizador", "^(?! bateria)(?=.* estabilizador(?:es)? )"))),
        // Kids first: a children's Galaxy Tab or Lenovo is still a kids tablet. Other makers have no sub.
        Map.entry("Tablet", List.of(
            r("Kids", " (?:kids?|ninos?|infantil(?:es)?|nenes|chicos) "),
            r("iPad", " ipad "),
            r("Samsung", " (?:samsung|galaxy tab) "),
            r("Lenovo", " lenovo "))),
        // The keyword tier's gamer and oficina keep winning (they are the first two rules); then the Mac, then the chip family: Core Ultra
        // before Intel Core, and the entry chips (Celeron, Pentium, Athlon, N-series) before both, since they are the "basic use" shelf.
        Map.entry("Notebook", List.of(
            r("gamer", " (?:gamer|gaming) "),
            r("oficina", " (?:oficina|business) "),
            r("macbook", " macbook "),
            r("core ultra", " (?:core ultra|ultra ?[3579]) "),
            r("básica", " (?:celeron|pentium|athlon|n100|n150|n200|n95|n97|n305|n4020|n4500|n5095|n5100|n6000|j4125) "),
            r("ryzen", " (?:ryzen[a-z]*|r[3579]) "),
            r("intel core", " (?:core i[3579]|core u?[3579]|i[3579]|ci[3579]|[uc][3579] [0-9]{3}[a-z]?) "))),
        // The platform, in the order of the Consola rules (GamingReglas.SUBS_CONSOLA); the first one named wins.
        Map.entry("Accesorio Gaming", List.of(
            r("pc portátil", " (?:steam deck|rog ally|legion go|msi claw|ayaneo|ayn odin|onexplayer|gpd win) "),
            r("playstation", " (?:ps1|ps2|ps3|ps4|ps5|psp|ps vita|psvita|playstation|ps portal|ps vr2?|psvr2?|dualsense|dualshock) "),
            r("xbox", " xbox "),
            r("nintendo switch", " (?:switch|swithc|nsw|ns2|sw2|joy con|joycon) "),
            r("nintendo", " (?:nintendo|3ds|2ds|dsi|nds|wii|game boy|gameboy|gba|gamecube|n64|snes|nes|virtual boy) "),
            r("retro", " (?:retro|retro bit|retrobit|sega|atari|famicom|dreamcast|saturn|master system|neo geo) "))),

        // A combo of keyboard and mouse is its own shelf, ahead of how either connects; a pad or a stand that names both is not one.
        Map.entry("Teclado", List.of(
            r("Combo teclado + mouse", "^(?! " + VENTA + "(?:pad|alfombrilla|soportes?|fundas?|limpiador|cepillo) )(?=.* (?:teclados?|keyboards?) )(?=.* (?:mouses?|ratones|raton) )"))),
        // Vertical, trackball and the ergonomic models of the office brands; a gaming mouse that calls its shape "ergonomic" stays gamer.
        Map.entry("Mouse", List.of(
            r("ergonómico", " (?:vertical|trackball|ergoball|ergo lift|mx ergo|ergo m575s?) "),
            r("ergonómico", "^(?!.* (?:gamer|gaming|razer|rgb) )(?=.* (?:ergonomic[oa]s?|ergonomic) )"))),
        // The three old keyword subs first (water cooling, a case fan, paste: same words as the keyword tier, so no stored sub changes);
        // then a CPU cooler by what only it names (CPU, a socket, a tower, a model line) and a fan by the rest. Paste, pads and
        // brackets are none of them. A bare 120/140 mm is a fan: a radiator is always read by the first rule.
        Map.entry("Cooler", List.of(
            r("líquida", "^(?!.* (?:pasta|grasa|pad|pads|thermal|termica|metal) )(?=.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) )"),
            r("gabinete", " (?:gabinete|case) "),
            r("pasta", " (?:grasa|pasta) "),
            r("Cooler de aire", COOLER_SIN_ACCESORIO + "(?=.* (?:cpu|procesador(?:es)?|amd|intel|am[345]|lga ?[0-9]+|1700|1200|1151|1851|115x|disipador(?:es)?|torre|aire|air|heatpipes?|tdp|hyper|frozn|corefrozr|astria|gamma|ak[0-9]+|ux[0-9]+|se 214) )"),
            r("Ventilador", COOLER_SIN_ACCESORIO + "(?=.* (?:fans?|ventiladores?|cryofan|(?:80|92|120|140|200) ?mm) )"))),
        // Barebone (sold without memory or disk) first, then the CPU maker; Apple's own chip names none.
        Map.entry("Mini PC", List.of(
            r("Barebone", " (?:barebones?|s ram|s memo|s memoria|sin memoria|sin ram|sin disco|s disco) "),
            r("AMD Ryzen", " (?:amd|ryzen[a-z]*|r[3579]|athlon) "),
            r("Intel", " (?:intel|core|celeron|pentium|i[3579]|ultra [3579]|cubi|brix) "))));

    static boolean handles(String categoria) {
        return POR_CATEGORIA.containsKey(categoria);
    }

    /** {@code ""} when no rule matches: a name that says nothing stays empty, never a guess. Call only when {@link #handles}. */
    static String sub(String categoria, String nombre) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
        for (Regla regla : POR_CATEGORIA.get(categoria)) {
            if (regla.patron().matcher(t).find()) return regla.sub();
        }
        return "";
    }
}

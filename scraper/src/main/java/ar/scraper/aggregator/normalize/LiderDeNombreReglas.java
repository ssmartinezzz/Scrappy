package ar.scraper.aggregator.normalize;

import java.util.List;
import java.util.regex.Pattern;

final class LiderDeNombreReglas {

    private static final String VENTA = "^ (?:(?:pack|set|kit|combo|promo|outlet|de|\\(outlet\\)|x ?[0-9]+|[0-9]+) +)*";
    private static final String ESTAMPA = "\"[^\"]+\"";
    private static final String TERMO_Y_BOTELLA = "Termo y Botella";
    private static final String ACCESORIO_GAMING = "Accesorio Gaming";
    private static final Pattern NADA = Pattern.compile("(?!)");

    private record Regla(String categoria, Pattern patron, Pattern veto) {
    }

    private static final List<Regla> REGLAS = List.of(
            regla("Perfume", "^ (?:edt|edp|eau)\\b|\\bedt de [0-9]+\\b"),
            regla("Mantel", VENTA + "(?:individual(?:es)? (?!cama|colchon|sommier)|camino de mesa\\b)",
                    "\\b(?:silla|sillon|cama|colchon|sommier|sabanas?|acolchado|juego de mesa|plaza|empaque|tenis|luces|puff)\\b"),
            regla("Ropa de Cama", VENTA + "fundas? (?:de |para )?(?:acolchado|edredon|duvet)\\b"),
            regla(TERMO_Y_BOTELLA, "^ (?:[^ ]+ ){0,2}(?:shaker|vaso mezclador|botella (?:agua )?(?:mezcladora|deportiva|termica))\\b",
                    "\\b(?:slime|slimelicious|monster jam|earth shaker|combo|creatina|whey|juguete|zapatillas?|remera|percusion|maraca)\\b"),
            regla("Celular", VENTA + "cargador(?:es)? (?:(?:de )?pared|[0-9]+ ?w|gan|(?:[^ ]+ )?gan)\\b",
                    "\\b(?:baterias?|pilas?|taladro|atornillador|[0-9]{2}(?:\\.[0-9])?v|electrico|solar|laptop|para notebook|monopatin|joystick)\\b"),
            regla("Accesorio de Caño", "^ (?:reduccion|cupla|niple|codo|buje|tee) (?:[^ ]+ )?galvanizad[oa]\\b"),
            regla("Máquina de Jardín", VENTA + "chip[ei]adora\\b"),
            regla("Accesorio para Mascota", "^ (?:filtros?|repuestos?) (?:para )?(?:bebedero|fuente)\\b.*\\b(?:perros?|gatos?|mascotas?)\\b"),
            regla("Cámara", "^ (?:combo|kit|set|pack) (?:de )?(?:x ?)?[0-9]* ?camaras? de seguridad\\b"),
            regla(ACCESORIO_GAMING, "\\bstream deck\\b|^ (?:kit de accesorios |base |volante |pedal(?:era|es)? )?moza\\b", "\\bfunda\\b|^ (?:teclado|mouse)\\b"),
            regla("Cooler", "^ fan (?=.*\\b(?:argb|rgb|pwm|120|140)\\b)"),
            regla("Wall Panel", VENTA + "panel(?:es)? (?:[^ ]+ )?acustic[oa]s?\\b", "\\bhexagonal(?:es)?\\b"),
            regla("Vinilo Decorativo", "^ (?:promo x[0-9]+ \\| )?(?:rollos? esmerilad|film (?:espejado|esmerilado))"),
            regla("Cemento", "\\bmezcla cementicia\\b", "\\b(?:impermeabilizante|hidrofug[oa]|adhesivo)\\b"),
            regla("Herramienta Manual", "^ llaves? combinadas?\\b.*\\b(?:mm|pulgadas|stanley|bahco|crique)\\b"),
            regla("Herraje", "^ (?:set )?ruedas? (?:de )?(?:silicona |goma )?para silla\\b"),
            regla("Artículo de Limpieza", "^ (?:alcohol isopropilico|barredora)\\b", "\\b(?:electrica|nafta|bateria)\\b"),
            regla("Soporte Monitor", "^ (?:soporte|brazo)\\b(?=.*\\bvesa\\b)(?=.*\\b(?:escritorio|monitor(?:es)?)\\b)", "\\b(?:tv|televisor|pared)\\b"),
            regla("TV y Audio", VENTA + "proyector\\b(?=.*\\b(?:xgimi|epson|benq|viewsonic|lumenes|lumens|ansi|full hd|fhd|1080p?|720p|4k|android|smart|hdmi|wifi|portatil)\\b)",
                    "\\b(?:luz fria|luz calida|exterior led|solar|astronauta|estrellas?|galaxia|planetario|soporte|holografico|navidad)\\b"),
            regla("Pollera", "^ mini (?:\\[|corduroy|denim|jean|skirt|gabardina)", "\\b(?:mochila|bag|short)\\b"),
            regla("Camisa", "^ shirt\\b", "\\bremera\\b"),
            regla("Pantalón", VENTA + "(?:palazzos?\\b|the perfect pants\\b)"),
            regla("Sweater", VENTA + "poleras?\\b"),
            regla("Remera", "^ (?:" + ESTAMPA + " )?(?:(?:regular|relaxed|oversized?|loose) fit|oversized?|heavyweight|raglan|(?:waffle )?henley|compression)(?: " + ESTAMPA + ")? $"),
            regla("Buzo", "\\b(?:crewneck|zippy)\\b|^ (?:essential )?(?:(?:quarter|half|full) )?zip(?: " + ESTAMPA + ")? $",
                    "\\b(?:remera|t-shirt|tee|sweater|polera|medias|socks|vestido|campera|musculosa|top|chaleco|body|conjunto|set|long ?sleeve|chomba)\\b"),
            regla("Musculosa", "\\b(?:cut off|sleeveless)\\b",
                    "\\b(?:shorts?|jean|denim|vestido|dress|top|body|camisa|buzo|hoodie|jogger|campera|chaleco|pantalon|calza|guantes?|vest)\\b"),
            regla("Grifería", "^ bidet (?:a tirador|c/t|monocomando|bimando|emb)"),
            regla("Campera", VENTA + "gamulan(?:es)?\\b"),
            regla("Juguete", "^ (?:munecas? )?barbie\\b", "\\b(?:mochila|remera|perfume|libro|zapatillas?|cartuchera|lunchera|vaso|bicicleta|body|mist|splash|toalla|manta)\\b"),
            regla("Zapatilla Skate", "\\bnike sb\\b", "\\b(?:dunk|remera|buzo|hoodie|gorra|pantalon|medias|campera|short|tee|cap|shirt)\\b"),
            regla("Suplemento", "\\b(?:hydromax|hmb)\\b", "\\b(?:proteina|creatina)\\b"),
            regla("BCAA", "\\biron gel bcaa\\b"),
            regla("Networking", "\\badap(?:tador)? bluetooth\\b(?=.*\\busb\\b)", "\\b(?:auto|auricular(?:es)?|parlante|musica|audio|receptor|joystick|control)\\b"),
            regla("Pintura", "\\bsub-?carroceria\\b"),
            regla("Cama", "^ combo .*\\bplazas?\\b.*\\bcama cajon\\b"),
            regla("Lámpara y Aplique", "^ barra de luz\\b", "\\b(?:auto|moto|camioneta|4x4)\\b"),
            regla("Zapatilla Running", "\\b(?:salomon ultra glide|juniper trail)\\b", "\\btrekking\\b"),
            regla("Zapatilla Trekking", "\\bzapatillas?\\b.*\\bhallpa\\b"),
            regla("Celular", "^ (?:notepaper|privacy) screen\\b"),
            regla("Quemadores", "\\bhydroxy ?(?:max|cut)\\b"),
            regla("Proteína", "\\b(?:nitro tech|syntha[ -]6)\\b", "\\b(?:glutamine|isolate|combo|creatina|amino)\\b"),
            regla("Medias", "\\bsocks\\b", "\\b(?:funko|figure|plush|fox socks)\\b"),
            regla("Alimentos", "\\b(?:erytritol|eritritol|xilitol|beef jerky)\\b|^ (?:pure via|chipa)\\b", "\\b(?:dental|bucal)\\b"));

    private static final Pattern PRENDA = Pattern.compile("\\b(?:camisetas?|jersey)\\b");
    private static final Pattern DE_EQUIPO = Pattern.compile("\\b(?:titular|alternativa|suplente|visitante|version jugador|version hincha"
            + "|mlb|nba|nfl|seleccion|2[3-7][ /]2[4-7]|match 20[0-9]{2}|river plate|boca juniors|racing club|san lorenzo|pumas|barcelona|real madrid)\\b");
    private static final Pattern NO_DE_EQUIPO = Pattern.compile("\\b(?:remera|termica|musculosa|buzo|short|entrenamiento)\\b");
    private static final Pattern EQUIPACION = Pattern.compile("\\b(?:visitante|local|alternativa|titular)\\b.*\\b(?:match|stadium|20[0-9]{2})\\b");

    private LiderDeNombreReglas() {}

    static String categoria(TextoClasificable texto) {
        String nombre = texto.normalizado();
        return REGLAS.stream()
                .filter(r -> r.patron().matcher(nombre).find() && !r.veto().matcher(nombre).find())
                .map(Regla::categoria).findFirst().orElse("");
    }

    static boolean esCamisetaDeEquipo(TextoClasificable texto) {
        String nombre = texto.normalizado();
        if (NO_DE_EQUIPO.matcher(nombre).find()) return false;
        return PRENDA.matcher(nombre).find() ? DE_EQUIPO.matcher(nombre).find() : EQUIPACION.matcher(nombre).find();
    }

    private static Regla regla(String categoria, String patron) {
        return new Regla(categoria, Pattern.compile(patron), NADA);
    }

    private static Regla regla(String categoria, String patron, String veto) {
        return new Regla(categoria, Pattern.compile(patron), Pattern.compile(veto));
    }
}

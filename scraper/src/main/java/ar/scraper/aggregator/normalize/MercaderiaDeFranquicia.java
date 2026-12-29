package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class MercaderiaDeFranquicia {

    private static final Set<String> SITIOS = Set.of("hadriatica");
    private static final Set<String> SIN_RESOLVER = Set.of("Otros", "Malla", "Zapatilla Running", "Zapatilla Urbana", "Botines", "Traje", "Campera", "Calza", "Short", "Top");
    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern PLATAFORMA = Pattern.compile("\\b(?:switch|ps[2345]|playstation|xbox|wii|juego|game card)\\b");

    private static final String DE_CONSOLA = "\\b(?:switch|ps[2345]|playstation|3ds)\\b";
    private static final String FIGURA = "Figura Coleccionable";
    private static final String JUGUETE = "Juguete";
    private static final String LIBRO = "Libro";
    private static final String BAZAR = "Bazar";
    private static final String OTROS = "Otros";
    private static final String VIDEOJUEGO = "Videojuego";

    private record Regla(String categoria, Pattern patron, Pattern veto) {
    }

    private static final List<Regla> OBJETOS = List.of(
            regla(VIDEOJUEGO, "\\bzelda\\b.*\\bjuego (?:candy|llavero|breath|pro controller)\\b"),
            regla("Ventilador", "\\bventilador\\b"),
            regla(JUGUETE, "\\bfunko\\b|\\bpocket pop\\b"),
            regla("Remera", "^(?:remera|shirt)\\b|\\b(?:remera|t shirt)\\b"),
            regla(JuegosYLibrosSubcategoryResolver.ROMPECABEZAS, "\\b(?:puzzles?|rompecabezas)\\b", "\\b(?:dragons|bandai|ultimagear|switch|3ds|plush|layton)\\b"),
            regla("Llavero", "\\b(?:rubber key holder|key rings)\\b"),
            regla(VIDEOJUEGO, "\\b(?:psikyo collection|pirate warriors|mario maker|artbook day one)\\b", "\\bplush\\b"),
            regla(FIGURA, "\\baction eva\\b|\\bchibi masters\\b"),
            regla(LIBRO, "\\b(?:comic|storybook|encyclopedia|golden book|artbook|passport to|short stories|kanzenban|libro)\\b", DE_CONSOLA),
            regla("Peluche", "\\b(?:plush|plushie|peluches?|mocchi|muneco suave)\\b", "\\b(?:keychain|llavero|backpack|mochila|slippers|pantuflas)\\b"),
            regla("Llavero", "\\b(?:hangers?|back ?pack buddies|rubber strap)\\b"),
            regla("Termo y Botella", "\\b(?:travel mug|water bottle|vaso termico|taza termica|insulated)\\b"),
            regla(BAZAR, "\\b(?:mugs?|tazas?|cookie jar|coasters?|posavasos|apoyavasos|salero|snack bowls|platos?|cubiertos|vasos?)\\b", "\\b(?:keychain|llavero|cafetera|sticker)\\b"),
            regla("Alimentos", "\\b(?:candy|candies|mints|sours|pez|gomitas|jellies)\\b", "\\b(?:shokugan|phone stand|candy series|candy toy|amiibo|switch|dispenser vacio|figure|set de anillos|llavero|reloj)\\b"),
            regla(JUGUETE, "\\b(?:rubik s?|nexcube|hanayama|puppet|titere|squish\\w*|squishies|stretcherz|break eez|bitzee|nerf|sonajero|muneca|bebote|puffups)\\b"),
            regla("Juego de Mesa", "\\b(?:monopoly|jenga|yahtzee|twister game|devir|hanafuda|playing cards|carcasson?ne|balancing tower|attack ball|juegos de lujo)\\b", "\\b(?:nintendo switch|ps[45]|xbox)\\b"),
            regla(OTROS, "\\b(?:pins?|pinverse)\\b", "\\b(?:llavero|keychain|control|cable)\\b"),
            regla(JUGUETE, "\\b(?:carrera (?:rc|go|first)|die cast|kart racers|pull speed|pista|playset|slot car|kart 360|tabletop racing|knex|bldr|building (?:small )?(?:set|toys|kit)|little people|arcade kit)\\b", "\\blego\\b"),
            regla("Consola", "\\brog ally\\b|\\bplug and play game console\\b"),
            regla("Joystick", "\\b(?:brawler64|joy ?pad|pro pad|wireless controller)\\b", "\\b(?:cases?|estuche|receiver|charger|dock|stand|grips?|skin|funda|cable|combo)\\b"),
            regla("Accesorio Gaming", "\\b(?:everdrive|flip grip|retro receiver|link cable|(?:battery pack|ac adapter|memory card) .*\\b(?:ds|gba|gamecube|wii)|case for .*controller)\\b", "\\bmicrosd\\b"),
            regla("TCG", "\\btop loaders\\b"),
            regla("Billetera", "\\b(?:wallet|billetera)\\b", "\\bproject mirai\\b"),
            regla("Bolso", "\\b(?:wet bag|snack bag|cosmetic bags?)\\b"),
            regla("Bijouterie", "\\b(?:anklet|pulsera de tobillo|ring set)\\b"),
            regla("Artículo de Bebé", "\\b(?:teether|babero|superbib)\\b"),
            regla("Conjunto", "\\b(?:gorro y (?:guantes|bufanda))\\b"),
            regla("Gorro", "\\b(?:beanie|gorro)\\b"),
            regla("Manta", "\\b(?:throw blanket|manta polar)\\b"),
            regla("Toalla", "\\b(?:bath towel|toalla de bano)\\b"),
            regla("Alfombra", "\\b(?:doormat|felpudo)\\b"),
            regla("Almohadón", "\\bcushion\\b"),
            regla("Mantel", "\\bmantel\\b"),
            regla("Accesorio de Baño", "\\bsoap dispenser\\b"),
            regla("Decoración", "\\b(?:cuadro [0-9]+x[0-9]+|shadow box|money (?:box|bank)|alcanc[a-z]+|framed (?:print|poster)|storage tin|alarm clock)\\b"),
            regla("Librería", "\\b(?:crayones|pen holder|pencil case|pen pouch|pens with|stationery|journal set|pen topper)\\b"),
            regla("Celular", "\\bbelkin\\b.*\\bcharger\\b", "\\bcable [0-9]|\\bcharger cable\\b|\\bcase\\b"),
            regla(FIGURA, "\\b(?:statue|f4f|first 4 figures|pixel pals|mini ?fig[a-z]+|figurines?|figura imantada|plastic figures|effectreme|luminasta|maximatic|champion class|espresto|yumemirize|re ment|doorables)\\b",
                    "\\b(?:edition switch|ps[2345]|xbox|nintendo switch|lego|llavero|keychain)\\b"),
            regla("Lámpara y Aplique", "\\b(?:lights?|luminart|lampara|lamp)\\b", "\\b(?:light up|light gray|light blue|switch|ps[2345]|ds|saber|figure|control|controller|bulb|headset|console|two brothers|and darkness|version)\\b"));

    private static final List<Regla> RESTO = List.of(
            regla(LIBRO, "\\b0[1-9]$"),
            regla(FIGURA, "\\b(?:banpresto|bandai|figures?|blind (?:box|bag)|random|mystery pack|jujutsu kaisen|evangelion|frieren|hatsune miku|poyotto|imagination|combination battle|pokepeace|buki collection|barco)\\b"),
            regla(VIDEOJUEGO, "\\b(?:ds|3ds|gba|dlc|remake|remastered|(?:launch|limited|special|collector s?|collectors|deluxe|day one|arcade|end of yorha|us|japan|american|amiibo) (?:edition|version)|bundle|trilogy|twin pack|rpg"
                            + "|mario party|new super mario bros|mystery dungeon|let s go|olympic games|cowabunga|shredder s|xenoblade|persona [345]|oninaki|resident evil|star ocean|mario all stars|dream collection)\\b",
                    "\\b(?:cards|magnets?|collectors? box|stickers?|magic the gathering|monopoly|vinyl|chocobo bundle|giftset|stationery)\\b"));

    private MercaderiaDeFranquicia() {
    }

    public static String objeto(String sitioKey, String nombre) {
        return SITIOS.contains(sitioKey) ? primera(OBJETOS, limpiar(nombre), "") : "";
    }

    public static String resolver(String sitioKey, String categoria, String nombre) {
        if (!SITIOS.contains(sitioKey) || !SIN_RESOLVER.contains(categoria)) return categoria;
        String texto = limpiar(nombre);
        String porPlataforma = PLATAFORMA.matcher(texto).find() && !OTROS.equals(categoria) ? VIDEOJUEGO : OTROS;
        return primera(RESTO, texto, porPlataforma);
    }

    private static String primera(List<Regla> reglas, String texto, String porDefecto) {
        return reglas.stream().filter(r -> r.patron().matcher(texto).find() && !r.veto().matcher(texto).find())
                .map(Regla::categoria).findFirst().orElse(porDefecto);
    }

    private static String limpiar(String texto) {
        return NO_ALNUM.matcher(AccentStripper.strip(texto.toLowerCase())).replaceAll(" ").trim();
    }

    private static Regla regla(String categoria, String patron) {
        return regla(categoria, patron, "(?!)");
    }

    private static Regla regla(String categoria, String patron, String veto) {
        return new Regla(categoria, Pattern.compile(patron), Pattern.compile(veto));
    }
}

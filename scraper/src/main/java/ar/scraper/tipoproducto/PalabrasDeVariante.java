package ar.scraper.tipoproducto;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class PalabrasDeVariante {

    private static final Pattern NUMERO_CORTO = Pattern.compile("v?\\d{1,2}|[a-z]|\\d+x\\d*");
    private static final Set<String> COMUN = Set.of(
            "pro", "select", "go", "plus", "max", "ultra", "mini", "lite", "se", "fe", "evo", "elite", "air", "slim", "neo", "super",
            "ti", "xt", "xtx", "ii", "iii", "iv", "edge", "fold", "flip", "tkl", "lcd", "ice", "left", "right",
            "touch", "base", "core", "hero", "superlight", "silent", "dual", "prime", "tuf", "strix", "gaming", "rog",
            "proart", "csm", "lx", "superstrike", "play", "active", "loop", "omni", "anywhere");
    private static final Set<String> CALZADO = Set.of("hi", "high", "low", "lo", "mid", "hyperfast", "sparkfusion", "league", "club",
            "academy", "match", "platform", "plataforma", "waterproof", "gtx", "vintage", "decode", "trail");
    private static final Map<String, Set<String>> POR_CATEGORIA = Map.of(
            "Zapatilla", CALZADO, "Botines", CALZADO, "Borcego", CALZADO,
            "GPU", Set.of("ventus", "shadow", "windforce", "eagle", "aero", "trio", "aorus", "suprim", "sff", "lp",
                    "master", "infinity", "challenger", "twin", "swift", "phoenix", "reaper", "stormx"),
            "RAM", Set.of("rgb", "sodimm"),
            "Fuente", Set.of("nm"),
            "Almacenamiento", Set.of("g4", "g5", "gen5"),
            "Motherboard", Set.of("gen5", "tomahawk", "mortar", "riptide", "taichi", "steel", "legend", "lightning",
                    "creator", "hdv", "pg", "mpg", "mag"));

    private PalabrasDeVariante() {
    }

    public static Predicate<String> de(String categoria) {
        Set<String> propias = POR_CATEGORIA.getOrDefault(categoria, Set.of());
        return w -> COMUN.contains(w) || propias.contains(w) || NUMERO_CORTO.matcher(w).matches();
    }
}

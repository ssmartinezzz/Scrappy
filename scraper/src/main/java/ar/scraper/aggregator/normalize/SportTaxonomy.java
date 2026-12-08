package ar.scraper.aggregator.normalize;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SportTaxonomy {

    private SportTaxonomy() {}

    public static final Map<String, String[]> KEYWORDS = new LinkedHashMap<>();

    static {
        KEYWORDS.put("futbol", new String[] {
            "futbol", "camiseta de futbol", "botin", "botines", "tachones", "arquero",
            "boca juniors", "river plate", "racing club", "independiente", "san lorenzo",
            "estudiantes", "velez", "newells", "rosario central", "talleres", "belgrano",
            "huracan", "lanus", "banfield", "gimnasia y esgrima", "argentinos juniors",
            "seleccion argentina", "afa", "football",
            "real madrid", "fc barcelona", "barcelona fc", "barca", "manchester united",
            "manchester city", "juventus", "psg", "paris saint germain", "inter miami",
            "milan", "bayern", "liverpool", "chelsea", "arsenal"
        });
        KEYWORDS.put("snowboard", new String[] {
            "snowboard", "snowboards", "snowboarding", "snow", "ski", "skis", "esqui", "anon"
        });
        KEYWORDS.put("natacion", new String[] {
            "natacion", "malla de natacion", "antiparra", "antiparras", "gorra de natacion",
            "gorro de natacion", "swim", "swimwear", "aleta", "aletas", "speedo"
        });
        KEYWORDS.put("hockey", new String[] { "hockey" });
        KEYWORDS.put("rugby", new String[] { "rugby" });
        KEYWORDS.put("tenis", new String[] {
            "tenis", "tennis", "padel", "paddle", "raqueta", "raquetas"
        });
        KEYWORDS.put("basquet", new String[] {
            "basquet", "basquetbol", "basket", "basketball", "nba"
        });
        KEYWORDS.put("voley", new String[] { "voley", "voleibol", "volley", "volleyball" });
        KEYWORDS.put("ciclismo", new String[] {
            "ciclismo", "ciclista", "ciclistas", "maillot", "mtb"
        });
        KEYWORDS.put("golf", new String[] { "golf" });
        KEYWORDS.put("combate", new String[] {
            "boxeo", "guantes de box", "guantes de boxeo", "vendas de boxeo", "bolsa de boxeo",
            "kickboxing", "kick boxing", "mma", "muay thai", "judo", "karate", "taekwondo",
            "jiu jitsu", "bjj"
        });
        KEYWORDS.put("running", new String[] { "running", "runner", "runners" });
        KEYWORDS.put("handball", new String[] { "handball" });
        KEYWORDS.put("escalada", new String[] { "escalada", "climbing" });
    }
}

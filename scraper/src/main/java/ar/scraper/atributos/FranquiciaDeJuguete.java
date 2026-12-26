package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.aggregator.text.AccentStripper;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FranquiciaDeJuguete {

    private static final Map<String, String> NOMBRE_DE_LA_FRANQUICIA_DE_TCG = Map.ofEntries(
            Map.entry(" pokemon", "Pokémon"),
            Map.entry(" dragon ball", "Dragon Ball"),
            Map.entry(" magic the gathering", "Magic: The Gathering"),
            Map.entry(" magic:", "Magic: The Gathering"),
            Map.entry(" mtg ", "Magic: The Gathering"),
            Map.entry(" magic lorwyn", "Magic: The Gathering"),
            Map.entry(" lorcana", "Lorcana"),
            Map.entry(" yu-gi-oh", "Yu-Gi-Oh!"),
            Map.entry(" yugioh", "Yu-Gi-Oh!"),
            Map.entry(" yu gi oh", "Yu-Gi-Oh!"),
            Map.entry(" yi gi oh", "Yu-Gi-Oh!"),
            Map.entry(" one piece", "One Piece"),
            Map.entry(" digimon", "Digimon"));

    private static final Map<String, List<String>> LICENCIADAS = licenciadas();

    private static final Map<String, List<String>> KEYWORDS_POR_FRANQUICIA = keywordsPorFranquicia();

    private static final Set<String> VOCABULARIO = Collections.unmodifiableSet(
            new LinkedHashSet<>(KEYWORDS_POR_FRANQUICIA.keySet()));

    private FranquiciaDeJuguete() {
    }

    private static Map<String, List<String>> licenciadas() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("Marvel", List.of(" marvel", " avengers", " spiderman", " spider-man", " spider man", " iron man",
                " capitan america", " hulk", " black panther", " deadpool", " wolverine", " thor ", " venom "));
        m.put("DC Comics", List.of(" dc comics", " batman", " superman", " wonder woman", " justice league",
                " harley quinn"));
        m.put("Star Wars", List.of(" star wars", " mandalorian", " darth vader", " stormtrooper", " grogu",
                " baby yoda"));
        m.put("Disney", List.of(" disney", " mickey", " minnie", " stitch", " toy story", " frozen", " moana",
                " vaiana", " encanto", " lilo ", " buzz lightyear", " nightmare before christmas"));
        m.put("Super Mario", List.of(" super mario", " mario ", " luigi ", " yoshi "));
        m.put("Zelda", List.of(" zelda"));
        m.put("Kirby", List.of(" kirby"));
        m.put("Animal Crossing", List.of(" animal crossing"));
        m.put("Splatoon", List.of(" splatoon"));
        m.put("Pikmin", List.of(" pikmin"));
        m.put("Sonic", List.of(" sonic "));
        m.put("Sanrio", List.of(" hello kitty", " sanrio", " kuromi", " my melody", " cinnamoroll"));
        m.put("Paw Patrol", List.of(" paw patrol", " patrulla canina"));
        m.put("Peppa Pig", List.of(" peppa"));
        m.put("Bluey", List.of(" bluey"));
        m.put("Harry Potter", List.of(" harry potter", " hogwarts"));
        m.put("Minecraft", List.of(" minecraft"));
        m.put("Fortnite", List.of(" fortnite"));
        m.put("Jurassic World", List.of(" jurassic"));
        m.put("Transformers", List.of(" transformers"));
        m.put("Tortugas Ninja", List.of(" tortugas ninja", " ninja turtles", " teenage mutant"));
        m.put("Stranger Things", List.of(" stranger things"));
        m.put("Five Nights at Freddy's", List.of(" five nights", " fnaf"));
        m.put("El Señor de los Anillos", List.of(" lord of the rings", " senor de los anillos"));
        m.put("Naruto", List.of(" naruto"));
        m.put("Demon Slayer", List.of(" demon slayer", " kimetsu"));
        m.put("Jujutsu Kaisen", List.of(" jujutsu"));
        m.put("Godzilla", List.of(" godzilla"));
        m.put("Los Simpson", List.of(" simpsons"));
        m.put("Power Rangers", List.of(" power rangers"));
        m.put("Final Fantasy", List.of(" final fantasy"));
        m.put("Kingdom Hearts", List.of(" kingdom hearts"));
        return Collections.unmodifiableMap(m);
    }

    private static Map<String, List<String>> keywordsPorFranquicia() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (String keyword : GarmentTaxonomy.KW_TCG_FRANQUICIA) {
            String nombre = NOMBRE_DE_LA_FRANQUICIA_DE_TCG.get(keyword);
            if (nombre == null) {
                throw new IllegalStateException("KW_TCG_FRANQUICIA keyword without a franchise name: " + keyword);
            }
            m.computeIfAbsent(nombre, k -> new ArrayList<>()).add(keyword);
        }
        LICENCIADAS.forEach((nombre, keywords) ->
                m.computeIfAbsent(nombre, k -> new ArrayList<>()).addAll(keywords));
        return Collections.unmodifiableMap(m);
    }

    public static Set<String> vocabularioCompleto() {
        return VOCABULARIO;
    }

    public static String de(String nombre) {
        if (StringUtils.isBlank(nombre)) return "";
        String texto = " " + AccentStripper.strip(nombre.toLowerCase()) + " ";
        for (Map.Entry<String, List<String>> e : KEYWORDS_POR_FRANQUICIA.entrySet()) {
            for (String keyword : e.getValue()) {
                if (texto.contains(keyword)) return e.getKey();
            }
        }
        return "";
    }
}

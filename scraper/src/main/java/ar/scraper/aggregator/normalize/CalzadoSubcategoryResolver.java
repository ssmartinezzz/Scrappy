package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class CalzadoSubcategoryResolver {

    private CalzadoSubcategoryResolver() {}

    private record Regla(String sub, Pattern patron) {}

    private static Regla r(String sub, String re) {
        return new Regla(sub, Pattern.compile(re));
    }

    private static final Map<String, List<Regla>> POR_CATEGORIA = Map.of(
        "Botines", List.of(
            r("futsal", " (?:ic|in|indoor|futsal|salon|sala|cubierta|papi|it) "),
            r("campo", " (?:terreno firme|firme|fg|mg|sg|hg|campo) "),
            r("césped sintético", " (?:tf|tt|turf|ag|sintetico|sintetica|artificial|multitapon|multitaco|society|cesped sintetico) "),
            r("campo", " (?:terreno|pasto|cesped|con tapones) ")),
        "Ojotas", List.of(
            r("clog", " (?:clogs?|zuecos?|crocband) "),
            r("slide", " (?:slides?|adilette|diapositivas?|chancletas?) "),
            r("ojota", "^(?:(?! sandalias? ).)*? (?:ojotas?|thong) "),
            r("sandalia", " sandalias? ")));

    private static final Map<String, Pattern> VETO = Map.of("Botines", Pattern.compile(" rugby "));

    static boolean handles(String categoria) {
        return POR_CATEGORIA.containsKey(categoria);
    }

    static Set<String> subs(String categoria) {
        return POR_CATEGORIA.getOrDefault(categoria, List.of()).stream().map(Regla::sub).collect(Collectors.toUnmodifiableSet());
    }

    static String sub(String categoria, String nombre) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
        Pattern veto = VETO.get(categoria);
        if (veto != null && veto.matcher(t).find()) return "";
        for (Regla regla : POR_CATEGORIA.get(categoria)) {
            if (regla.patron().matcher(t).find()) return regla.sub();
        }
        return "";
    }
}

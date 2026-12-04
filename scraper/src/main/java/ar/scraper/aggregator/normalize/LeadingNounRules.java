package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class LeadingNounRules {

    static final String PREFIJO_COMUN = "pack|grande|chico|x|de|caja|promo|combo|outlet|m2|2x1|3m|unidades|set|kit|mini";

    private static final Pattern PUNTUACION = Pattern.compile("[/:,;+()\\[\\]]");
    private static final Pattern BLANCOS = Pattern.compile("\\s+");

    private record Regla(String cat, String sub, String[] lideres, String[] alguna, String[] veto) {}

    private final Map<String, String> claves;
    private final List<Regla> reglas;
    private final Pattern prefijo;

    LeadingNounRules(String vocabulario, Map<String, String> claves, String prefijoPropio) {
        this.claves = claves;
        this.reglas = Arrays.stream(vocabulario.split(";", -1)).map(LeadingNounRules::regla).toList();
        this.prefijo = Pattern.compile("^ (?:(?:" + PREFIJO_COMUN + (prefijoPropio.isEmpty() ? "" : "|" + prefijoPropio)
            + "|x?[0-9]+(?:[.,][0-9]+)?)\\s+)+");
    }

    boolean handles(String categoria) {
        return claves.containsKey(categoria);
    }

    java.util.Set<String> subs(String categoria) {
        String clave = claves.get(categoria);
        return reglas.stream().filter(r -> r.cat().equals(clave) && !r.sub().isEmpty()).map(Regla::sub)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    String resolver(String categoria, String nombre) {
        String clave = claves.get(categoria);
        String n = " " + BLANCOS.matcher(PUNTUACION.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll(" ")).replaceAll(" ").trim() + " ";
        String sin = prefijo.matcher(n).replaceFirst(" ");
        for (Regla r : reglas) {
            if (r.cat().equals(clave) && empiezaCon(sin, r.lideres()) && (r.alguna() == null || contiene(n, r.alguna()))
                    && (r.veto() == null || !contiene(n, r.veto()))) {
                return r.sub();
            }
        }
        return "";
    }

    private static boolean empiezaCon(String texto, String[] palabras) {
        return Arrays.stream(palabras).anyMatch(texto::startsWith);
    }

    private static boolean contiene(String texto, String[] palabras) {
        return Arrays.stream(palabras).anyMatch(texto::contains);
    }

    private static Regla regla(String fila) {
        String[] f = Arrays.copyOf(fila.split("\\|", -1), 5);
        return new Regla(f[0], f[1], f[2].split(",", -1), lista(f[3]), lista(f[4]));
    }

    private static String[] lista(String campo) {
        return StringUtils.isEmpty(campo) ? null : campo.split(",", -1);
    }
}

package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.belleza.Concentracion;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class ConcentracionDePerfume {

    private static final Map<Concentracion, Pattern> POR_PRECEDENCIA = precedencia();

    private ConcentracionDePerfume() {
    }

    private static Map<Concentracion, Pattern> precedencia() {
        Map<Concentracion, Pattern> m = new LinkedHashMap<>();
        m.put(Concentracion.BODY_SPLASH, palabras("body splash", "splash", "body mist", "hair mist", "mist", "bruma"));
        m.put(Concentracion.EAU_DE_PARFUM, palabras("edp", "eau de parfum", "eau de parfume"));
        m.put(Concentracion.EAU_DE_TOILETTE, palabras("edt", "eau de toilette", "eau de toilet"));
        m.put(Concentracion.COLONIA, palabras("edc", "eau de cologne", "agua de colonia", "cologne", "colonia"));
        m.put(Concentracion.EXTRACTO, palabras("extrait", "extracto", "extrait de parfum", "parfum"));
        return m;
    }

    private static Pattern palabras(String... frases) {
        StringBuilder sb = new StringBuilder("(?<![a-z0-9])(?:");
        for (int i = 0; i < frases.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(frases[i]));
        }
        return Pattern.compile(sb.append(")(?![a-z0-9])").toString());
    }

    public static Concentracion de(String nombre) {
        if (StringUtils.isBlank(nombre)) return Concentracion.DESCONOCIDA;
        String n = AccentStripper.strip(nombre.toLowerCase());
        for (Map.Entry<Concentracion, Pattern> e : POR_PRECEDENCIA.entrySet()) {
            if (e.getValue().matcher(n).find()) return e.getKey();
        }
        return Concentracion.DESCONOCIDA;
    }
}

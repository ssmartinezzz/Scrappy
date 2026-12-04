package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModeloDeCalzado {

    private static final Map<String, String> ALIAS = Map.ofEntries(
            Map.entry("af1", "Air Force 1"),
            Map.entry("air force one", "Air Force 1"),
            Map.entry("jordan 1", "Air Jordan 1"),
            Map.entry("jordan 3", "Air Jordan 3"),
            Map.entry("jordan 4", "Air Jordan 4"),
            Map.entry("jordan 5", "Air Jordan 5"),
            Map.entry("jordan 6", "Air Jordan 6"),
            Map.entry("jordan 11", "Air Jordan 11"),
            Map.entry("x ultra", "X Ultra"),
            Map.entry("x-ultra", "X Ultra"),
            Map.entry("1080", "New Balance 1080"),
            Map.entry("1080v", "New Balance 1080"),
            Map.entry("990", "New Balance 990"),
            Map.entry("880", "New Balance 880"),
            Map.entry("860", "New Balance 860"),
            Map.entry("hoka mach", "Hoka Mach"),
            Map.entry("mach 4", "Hoka Mach"),
            Map.entry("mach 5", "Hoka Mach"),
            Map.entry("mach 6", "Hoka Mach"),
            Map.entry("wind iv", "Wind 4"),
            Map.entry("gel-", "Gel"),
            Map.entry("era vans", "Era"),
            Map.entry("authentic vans", "Authentic"),
            Map.entry("pure dc", "DC Pure"),
            Map.entry("dc court", "DC Court"),
            Map.entry("sb zoom blazer", "SB Blazer"),
            Map.entry("sb blazer", "SB Blazer"),
            Map.entry("sb dunk", "SB Dunk"),
            Map.entry("panda dunk", "Dunk Low"),
            Map.entry("suede puma", "Suede"),
            Map.entry("basket puma", "Basket"),
            Map.entry("cali puma", "Cali"),
            Map.entry("chuck taylor", "Chuck Taylor All Star"),
            Map.entry("all star", "Chuck Taylor All Star"),
            Map.entry("skechers uno", "Uno"),
            Map.entry("boost 350", "Yeezy Boost 350"),
            Map.entry("boost 700", "Yeezy Boost 700"),
            Map.entry("foam runner", "Yeezy Foam Runner"),
            Map.entry("new balance 550", "New Balance 550"),
            Map.entry("new balance 990", "New Balance 990"),
            Map.entry("new balance 2002", "New Balance 2002"),
            Map.entry("new balance 574", "New Balance 574"),
            Map.entry("new balance 327", "New Balance 327"),
            Map.entry("nmd", "NMD"),
            Map.entry("rs-x", "RS-X"),
            Map.entry("r78", "R78"),
            Map.entry("ca pro", "CA Pro"),
            Map.entry("ca match", "CA Match"),
            Map.entry("gc alpha", "GC Alpha"),
            Map.entry("acd classic", "ACD Classic"),
            Map.entry("vl court", "VL Court"),
            Map.entry("bb 4000", "BB 4000"),
            Map.entry("mc trainer", "MC Trainer"),
            Map.entry("club ii", "Club II"));

    private static final Set<String> SIN_MODELO = Set.of(
            "dc shoes", "etnies", "emerica", "vans", "columbia", "merrell", "lacoste", "converse", "outdoor",
            "max cushioning", "chicago", "bred", "royal", "university blue", "travis scott", "off-white",
            "fragment", "union la");

    private static final Map<UsoDeCalzado, List<String[]>> LISTAS_POR_USO = listasPorUso();

    private static final Map<String, String> CANONICO_POR_KEYWORD = canonicoPorKeyword();

    private static final Set<String> VOCABULARIO = Collections.unmodifiableSet(
            new LinkedHashSet<>(CANONICO_POR_KEYWORD.values()));

    private ModeloDeCalzado() {
    }

    private static Map<UsoDeCalzado, List<String[]>> listasPorUso() {
        Map<UsoDeCalzado, List<String[]>> m = new EnumMap<>(UsoDeCalzado.class);
        m.put(UsoDeCalzado.RUNNING, List.of(GarmentTaxonomy.KW_RUNNING_MODELO, GarmentTaxonomy.KW_RUNNING_X_ULTRA,
                GarmentTaxonomy.KW_RUNNING_ZAPATILLA));
        m.put(UsoDeCalzado.ENTRENAMIENTO, List.of(GarmentTaxonomy.KW_TRAINING_MODELO,
                GarmentTaxonomy.KW_TRAINING_ZAPATILLA));
        m.put(UsoDeCalzado.SKATE, List.of(GarmentTaxonomy.KW_SKATE_MODELO, GarmentTaxonomy.KW_SKATE_ZAPATILLA));
        m.put(UsoDeCalzado.URBANA, List.of(GarmentTaxonomy.KW_URBANA_MODELO, GarmentTaxonomy.KW_URBANA_ZAPATILLA));
        m.put(UsoDeCalzado.TREKKING, List.<String[]>of(GarmentTaxonomy.KW_TREKKING_MODELO));
        m.put(UsoDeCalzado.SNEAKER, List.<String[]>of(GarmentTaxonomy.KW_SNEAKER_MODELO));
        return m;
    }

    private static Map<String, String> canonicoPorKeyword() {
        Map<String, String> m = new HashMap<>();
        for (List<String[]> listas : LISTAS_POR_USO.values()) {
            for (String[] lista : listas) {
                for (String keyword : lista) {
                    String canonico = canonicoDe(keyword);
                    if (!canonico.isEmpty()) m.put(keyword, canonico);
                }
            }
        }
        return m;
    }

    static String canonicoDe(String keyword) {
        String base = StringUtils.strip(keyword);
        if (SIN_MODELO.contains(base)) return "";
        String alias = ALIAS.get(base);
        return alias != null ? alias : conMayusculas(base);
    }

    private static String conMayusculas(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        boolean inicio = true;
        for (char c : texto.toCharArray()) {
            sb.append(inicio ? Character.toUpperCase(c) : c);
            inicio = c == ' ' || c == '-';
        }
        return sb.toString();
    }

    public static Set<String> vocabularioCompleto() {
        return VOCABULARIO;
    }

    public static String de(String nombre, UsoDeCalzado uso) {
        List<String[]> listas = LISTAS_POR_USO.get(uso);
        if (listas == null || StringUtils.isBlank(nombre)) return "";
        String texto = " " + AccentStripper.strip(nombre.toLowerCase()) + " ";
        String mejor = "";
        int largo = 0;
        for (String[] lista : listas) {
            for (String keyword : lista) {
                String canonico = CANONICO_POR_KEYWORD.get(keyword);
                if (canonico == null || !texto.contains(keyword)) continue;
                int candidato = canonico.length();
                if (candidato > largo) {
                    largo = candidato;
                    mejor = canonico;
                }
            }
        }
        return mejor;
    }
}

package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ModeloDeCalzado {

    private static final Map<UsoDeCalzado, List<String[]>> LISTAS_POR_USO = listasPorUso();

    private static final Set<String> VOCABULARIO = vocabulario();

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

    private static Set<String> vocabulario() {
        Set<String> todos = new LinkedHashSet<>();
        for (List<String[]> listas : LISTAS_POR_USO.values()) {
            for (String[] lista : listas) {
                for (String keyword : lista) todos.add(canonico(keyword));
            }
        }
        return Collections.unmodifiableSet(todos);
    }

    private static String canonico(String keyword) {
        return StringUtils.strip(keyword);
    }

    public static Set<String> vocabularioCompleto() {
        return VOCABULARIO;
    }

    public static String de(String nombre, UsoDeCalzado uso) {
        List<String[]> listas = LISTAS_POR_USO.get(uso);
        if (listas == null || StringUtils.isBlank(nombre)) return "";
        String texto = " " + AccentStripper.strip(nombre.toLowerCase()) + " ";
        String mejor = "";
        for (String[] lista : listas) {
            for (String keyword : lista) {
                if (!texto.contains(keyword)) continue;
                String candidato = canonico(keyword);
                if (candidato.length() > mejor.length()) mejor = candidato;
            }
        }
        return mejor;
    }
}

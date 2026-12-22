package ar.scraper.catalog;

import org.apache.commons.lang3.StringUtils;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ArbolDeCategorias {

    public record Hoja(String categoria, String rubro, String sub, long n) {
    }

    private record Rama(String categoria, String rubro) {
    }

    private static final Comparator<CategoriaFaceta> ORDEN = Comparator
            .comparingLong(CategoriaFaceta::n).reversed()
            .thenComparing(CategoriaFaceta::categoria)
            .thenComparing(CategoriaFaceta::rubro);

    private static final Comparator<SubCategoriaFaceta> ORDEN_SUBS = Comparator
            .comparingLong(SubCategoriaFaceta::n).reversed()
            .thenComparing(SubCategoriaFaceta::valor);

    private ArbolDeCategorias() {
    }

    public static List<CategoriaFaceta> armar(List<Hoja> hojas) {
        Map<Rama, List<Hoja>> ramas = new LinkedHashMap<>();
        for (Hoja hoja : hojas) {
            if (StringUtils.isBlank(hoja.categoria())) continue;
            ramas.computeIfAbsent(new Rama(hoja.categoria(), hoja.rubro()), r -> new java.util.ArrayList<>()).add(hoja);
        }
        return ramas.entrySet().stream()
                .map(e -> new CategoriaFaceta(e.getKey().categoria(), e.getKey().rubro(),
                        e.getValue().stream().mapToLong(Hoja::n).sum(), subsDe(e.getValue())))
                .sorted(ORDEN)
                .toList();
    }

    private static List<SubCategoriaFaceta> subsDe(List<Hoja> hojas) {
        return hojas.stream()
                .filter(h -> StringUtils.isNotBlank(h.sub()))
                .map(h -> new SubCategoriaFaceta(h.sub(), h.n()))
                .sorted(ORDEN_SUBS)
                .toList();
    }
}

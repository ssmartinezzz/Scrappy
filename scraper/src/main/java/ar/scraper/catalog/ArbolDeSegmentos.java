package ar.scraper.catalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ArbolDeSegmentos {

    public record Nodo(int id, Integer padreId, String slug, String etiqueta) {
    }

    private ArbolDeSegmentos() {
    }

    public static List<SegmentoFaceta> armar(List<Nodo> nodos, Map<Integer, Long> directos) {
        Map<Integer, Nodo> porId = new HashMap<>();
        Map<Integer, List<Nodo>> hijos = new HashMap<>();
        for (Nodo n : nodos) {
            porId.put(n.id(), n);
            hijos.computeIfAbsent(n.padreId() == null ? -1 : n.padreId(), k -> new ArrayList<>()).add(n);
        }
        Map<Integer, Long> totales = new HashMap<>();
        directos.forEach((id, cuenta) -> {
            Nodo actual = porId.get(id);
            while (actual != null) {
                totales.merge(actual.id(), cuenta, Long::sum);
                actual = actual.padreId() == null ? null : porId.get(actual.padreId());
            }
        });
        List<SegmentoFaceta> salida = new ArrayList<>();
        recorrer(-1, null, hijos, totales, salida);
        return List.copyOf(salida);
    }

    private static void recorrer(int padreId, String padreSlug, Map<Integer, List<Nodo>> hijos,
                                 Map<Integer, Long> totales, List<SegmentoFaceta> salida) {
        List<Nodo> nivel = new ArrayList<>(hijos.getOrDefault(padreId, List.of()));
        nivel.removeIf(n -> totales.getOrDefault(n.id(), 0L) == 0);
        nivel.sort(Comparator.<Nodo>comparingLong(n -> totales.get(n.id())).reversed()
                .thenComparing(Nodo::slug));
        for (Nodo n : nivel) {
            salida.add(new SegmentoFaceta(n.slug(), n.etiqueta(), padreSlug, totales.get(n.id())));
            recorrer(n.id(), n.slug(), hijos, totales, salida);
        }
    }
}

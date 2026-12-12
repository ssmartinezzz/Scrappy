package ar.scraper.model;

import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record SegmentoRef(String slug, String etiqueta, String capacidad, List<Nodo> ruta) {

    public record Nodo(String slug, String etiqueta) {
    }

    public static String normalizar(String slug) {
        return StringUtils.trimToNull(StringUtils.lowerCase(slug, Locale.ROOT));
    }

    public static Optional<Nodo> ancestroComun(List<SegmentoRef> segmentos) {
        if (segmentos.isEmpty() || segmentos.contains(null)) return Optional.empty();
        List<Nodo> base = segmentos.get(0).ruta();
        int largo = 0;
        while (largo < base.size() && todosTienenEnLaPosicion(segmentos, largo, base.get(largo))) largo++;
        return largo == 0 ? Optional.empty() : Optional.of(base.get(largo - 1));
    }

    private static boolean todosTienenEnLaPosicion(List<SegmentoRef> segmentos, int posicion, Nodo nodo) {
        return segmentos.stream().allMatch(s -> s.ruta().size() > posicion && s.ruta().get(posicion).equals(nodo));
    }

    public boolean contiene(String slugNormalizado) {
        return ruta.stream().anyMatch(n -> n.slug().equals(slugNormalizado));
    }

    public SegmentoRef {
        capacidad = StringUtils.defaultString(capacidad);
        ruta = ruta == null ? List.of() : List.copyOf(ruta);
    }
}

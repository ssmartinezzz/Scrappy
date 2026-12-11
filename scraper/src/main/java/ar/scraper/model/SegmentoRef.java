package ar.scraper.model;

import org.apache.commons.lang3.StringUtils;

import java.util.List;

public record SegmentoRef(String slug, String etiqueta, String capacidad, List<Nodo> ruta) {

    public record Nodo(String slug, String etiqueta) {
    }

    public SegmentoRef {
        capacidad = StringUtils.defaultString(capacidad);
        ruta = ruta == null ? List.of() : List.copyOf(ruta);
    }
}

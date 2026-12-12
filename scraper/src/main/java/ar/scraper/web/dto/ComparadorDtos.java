package ar.scraper.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import ar.scraper.model.SegmentoRef;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

public final class ComparadorDtos {

    private ComparadorDtos() {}

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Grupo {
        private String nombre;
        private String categoria;
        private String img;
        private int sitios;
        private double precioMin;
        private double precioMax;
        private double ahorroPct;
        private List<Precio> precios;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private SegmentoCompacto segmento;
    }

    public record SegmentoCompacto(String slug, String etiqueta) {
        public static SegmentoCompacto de(SegmentoRef.Nodo nodo) {
            return new SegmentoCompacto(nodo.slug(), nodo.etiqueta());
        }

        public static SegmentoCompacto de(SegmentoRef segmento) {
            return segmento == null ? null : new SegmentoCompacto(segmento.slug(), segmento.etiqueta());
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Precio {
        private String sitio;
        private double precio;
        private String url;
        private String img;
        private Double precioOrig;
        private String badge;
        private String stock;
        private String vistoEnStockAt;
        private String stockChequeadoAt;
        private SegmentoCompacto segmento;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Hermano {
        private String sitio;
        private String url;
        private String key;
        private double precio;
        private String img;
        private String stock;
        private JsonNode historial;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class BusquedaExterna {
        private String searchUrl;
        private String queryUsada;
        private List<ResultadoExterno> resultados;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ResultadoExterno {
        private String titulo;
        private double precio;
        private String url;
        private String thumbnail;
        private String condicion;
        private String sitio;
        private String fecha;
    }
}

package ar.scraper.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

public final class MarcasPicksDtos {

    private MarcasPicksDtos() {}

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Marca {
        private String marca;
        private int count;
        private String rubro;
        private String img;
        private long mediana;
        private long precioMin;
        private long precioMax;
        private String topCats;
        private BestPick bestPick;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class BestPick {
        private String nombre;
        private double precio;
        private String url;
        private String img;
        private String badge;
        private Integer scoreP;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class MejoresCategoria {
        private String categoria;
        private int count;
        private String rubro;
        private String imgCat;
        private long mediana;
        private List<Pick> picks;
    }

    /** One keyset page of brands; {@code nextCursor} is null on the last page (and still serialised). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class MarcasPagina {
        private List<Marca> marcas;
        private String nextCursor;
        private int total;
    }

    /** One keyset page of a category's ranking; {@code nextCursor} is null on the last page (and still serialised). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class PicksPagina {
        private List<Pick> picks;
        private String nextCursor;
        private int total;
        /** Capacity buckets of the list BEFORE the capacity filter (so the chips stay stable); empty when the category has none. */
        private List<Capacidad> capacidades = List.of();
        /** What the bucket row is called ("Capacidad", "Potencia"); empty when the category has none. */
        private String capacidadTitulo = "";

        public PicksPagina(List<Pick> picks, String nextCursor, int total) {
            this.picks = picks;
            this.nextCursor = nextCursor;
            this.total = total;
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Capacidad {
        private String slug;
        private String label;
        private int count;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Pick {
        private String tipo;
        private String label;
        private String nombre;
        private double precio;
        private int cantidadUnidades;
        private boolean esPack;
        private double precioUnitario;
        private String url;
        private String img;
        private String sitio;
        private String marca;
        private Integer scoreP;
        private String badge;
        private String segment;
        private Integer pctil;
        private Double precioOrig;
        private String subCategoria;
        /** {@code en_stock} | {@code sin_stock} | {@code desconocido}, derived when the view is built. */
        private String stock;
        private String vistoEnStockAt;
        private String stockChequeadoAt;
        /** The product's short handle ({@code ProductKey.of(url)}): the detail panel hydrates and links /historial by it. */
        private String key;
    }
}

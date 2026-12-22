package ar.scraper.web.dto;

import ar.scraper.catalog.CategoriaFaceta;
import ar.scraper.catalog.Facets;
import ar.scraper.catalog.FranjaDePrecio;
import ar.scraper.catalog.SegmentoFaceta;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.json.ProductJson;
import ar.scraper.json.SegmentoJson;
import ar.scraper.catalog.ProductKey;
import ar.scraper.model.Product;
import ar.scraper.model.promo.PromoVigente;
import ar.scraper.promos.ResumenDePromos;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

public final class CatalogoDtos {

    private CatalogoDtos() {}

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Catalogo {
        private Meta meta;
        private List<ProductoRow> productos;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String nextCursor;

        public Catalogo(Meta meta, List<ProductoRow> productos) {
            this(meta, productos, null);
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Meta {
        private String moneda;
        private double precioMin;
        private double precioMax;
        private double rangMin;
        private double rangMax;
        private String fecha;
        private FacetsDto facets;
        private Map<String, Long> marcas;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Map<String, String> errores;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Map<String, ObjectNode> segmentosStats;

        public Meta(String moneda, double precioMin, double precioMax, double rangMin, double rangMax, String fecha,
                    FacetsDto facets, Map<String, Long> marcas, Map<String, String> errores) {
            this(moneda, precioMin, precioMax, rangMin, rangMax, fecha, facets, marcas, errores, null);
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FacetsDto {
        private Map<String, Long> talles;
        private Map<String, Long> generos;
        private Map<String, Long> categorias;
        private Map<String, Long> marcas;
        private Map<String, Long> badges;
        private Map<String, Long> subCategorias;
        private Map<String, Long> fits;
        private Map<String, Long> estampados;
        private Map<String, Long> escotes;
        private Map<String, Long> colorDominantes;
        private Map<String, Long> deportes;
        private Map<String, Long> rubros;
        private long gymratCount;
        private long packCount;
        private List<SegmentoFaceta> segmentos;
        private List<CategoriaFaceta> arbolCategorias;
        private List<FranjaDePrecio> precios;

        public static FacetsDto vacio() {
            Map<String, Long> m = Map.of();
            return new FacetsDto(m, m, m, m, m, m, m, m, m, m, m, null, 0, 0, null, null, null);
        }

        public FacetsDto conDetalle(List<SegmentoFaceta> arbolDeSegmentos, List<CategoriaFaceta> categoriasEnArbol,
                                    List<FranjaDePrecio> franjas) {
            segmentos = arbolDeSegmentos;
            arbolCategorias = categoriasEnArbol;
            precios = franjas;
            return this;
        }

        public static FacetsDto of(Facets f, Map<String, Long> rubros, long gymrat, long packs) {
            return new FacetsDto(f.talles(), f.generos(), f.categorias(), f.marcas(), f.badges(),
                    f.subCategorias(), f.fits(), f.estampados(), f.escotes(), f.colorDominantes(), f.deportes(),
                    rubros, gymrat, packs, null, null, null);
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ProductoRow {
        private String key;
        private String sitio;
        private String nombre;
        private double precio;
        private Double precioOrig;
        private boolean descuento;
        private String url;
        private String img;
        private String categoria;
        private String genero;
        private String marca;
        private String rubro;
        private String deporte;
        private boolean gymrat;
        private boolean marcaPremium;
        private int cantidadUnidades;
        private boolean esPack;
        private double precioUnitario;
        private String stock;
        private String vistoEnStockAt;
        private String stockChequeadoAt;
        @JsonProperty("sub_categoria")
        private String subCategoria;
        private List<String> talles;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Ml ml;
        private Senal senal;
        private SenalFinanciacion senalFinanciacion;
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private PromoDtos.Mejor mejorPromo;
        private List<String> medios = List.of();
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private ObjectNode segmento;

        public static ProductoRow of(Product p, String presetActivoLabel) {
            return of(p, presetActivoLabel, PoliticaStock.porDefecto());
        }

        public static ProductoRow of(Product p, String presetActivoLabel, PoliticaStock politica) {
            return of(p, presetActivoLabel, politica, List.of());
        }

        public static ProductoRow of(Product p, String presetActivoLabel, PoliticaStock politica,
                                     List<PromoVigente> promos) {
            String img = ProductJson.safe(p.imagenUrl());
            if (img.startsWith("//")) img = "https:" + img;
            var r = new ProductoRow();
            r.key = ProductKey.of(p.url());
            r.sitio = ProductJson.safe(p.sitio());
            r.nombre = ProductJson.safe(p.nombre());
            r.precio = p.precio();
            r.precioOrig = p.precioOriginal();
            r.descuento = p.tieneDescuento();
            r.url = ProductJson.safe(p.url());
            r.img = img;
            r.categoria = ProductJson.safe(p.categoria());
            r.genero = ProductJson.safe(p.genero());
            r.marca = ProductJson.safe(p.marca());
            r.rubro = p.rubro() != null ? p.rubro() : "indumentaria";
            r.deporte = ProductJson.safe(p.deporte());
            r.gymrat = p.gymrat();
            r.marcaPremium = p.marcaPremium();
            r.cantidadUnidades = p.cantidadUnidades();
            r.esPack = p.esPack();
            r.precioUnitario = ProductJson.precioUnitario(p);
            r.stock = politica.estado(p).wire();
            r.vistoEnStockAt = ProductJson.iso(p.vistoEnStockAt());
            r.stockChequeadoAt = ProductJson.iso(p.stockChequeadoAt());
            r.subCategoria = ProductJson.safe(p.subCategoria());
            r.talles = p.talles() != null ? p.talles() : List.of();
            if (p.ml() != null) {
                var m = p.ml();
                r.ml = new Ml(m.badge() != null ? m.badge() : "",
                        m.badges() != null ? m.badges() : List.of(),
                        m.scoreP(), m.ofertaReal(),
                        m.tendencia() != null ? m.tendencia() : "estable",
                        m.pctilCategoria(), m.zScore(),
                        m.segment() != null ? m.segment() : "standard",
                        m.segmento());
            }
            if (p.segmento() != null) r.segmento = SegmentoJson.de(p.segmento());
            Product.SenalCompra s = p.senal() != null ? p.senal() : Product.SenalCompra.EMPTY;
            r.senal = new Senal(s.senal(), s.scoreCompra(), s.confianzaDeflactor().name().toLowerCase());
            Product.SenalFinanciacion f = p.finan() != null ? p.finan() : Product.SenalFinanciacion.EMPTY;
            r.senalFinanciacion = new SenalFinanciacion(f.senal(), f.ahorroReal(), f.vp(), presetActivoLabel);
            r.mejorPromo = ResumenDePromos.mejor(promos).map(PromoDtos.Mejor::of).orElse(null);
            r.medios = ResumenDePromos.medios(promos);
            return r;
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Ml {
        private String badge;
        private List<String> badges;
        private int scoreP;
        private boolean ofertaReal;
        private String tendencia;
        private int pctil;
        @JsonProperty("zScore")
        private double zScore;
        private String segment;
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        private String segmento;

        public Ml(String badge, List<String> badges, int scoreP, boolean ofertaReal, String tendencia, int pctil,
                  double zScore, String segment) {
            this(badge, badges, scoreP, ofertaReal, tendencia, pctil, zScore, segment, "");
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Senal {
        private String senal;
        private int scoreCompra;
        private String confianza;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SenalFinanciacion {
        private String senal;
        private double ahorroReal;
        private double vp;
        private String presetLabel;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ProductoDetalle {
        private ObjectNode producto;
        private JsonNode historial;
        private List<PromoDtos.Promo> promos = List.of();
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private ObjectNode segmentoStats;

        public ProductoDetalle(ObjectNode producto, JsonNode historial) {
            this.producto = producto;
            this.historial = historial;
        }

        public ProductoDetalle(ObjectNode producto, JsonNode historial, List<PromoDtos.Promo> promos) {
            this(producto, historial, promos, null);
        }
    }
}

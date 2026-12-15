package ar.scraper.model;

import java.time.Instant;
import java.util.List;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.promo.PromoFinanciacion;
import lombok.Builder;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Validate;

@Builder(toBuilder = true)
public record Product(
        String sitio,
        String nombre,
        double precio,
        Double precioOriginal,
        String url,
        String imagenUrl,
        String categoria,
        String genero,
        List<String> talles,
        MlScore ml,
        String marca,
        String rubro,
        boolean gymrat,
        boolean marcaPremium,
        SenalCompra senal,
        SenalFinanciacion finan,
        int cantidadUnidades,
        String subCategoria,
        String deporte,
        VisualAttrs visual,
        Integer sitioCategoriaOrigenId,
        Boolean enStock,
        Instant vistoEnStockAt,
        Instant stockChequeadoAt,
        List<PromoFinanciacion> promos,
        boolean nombreProvisional,
        Atributos atributos,
        SegmentoRef segmento,
        TipoRef tipo
) implements Comparable<Product> {

    public Product {
        Validate.notBlank(sitio, "sitio must not be blank");
        Validate.notBlank(nombre, "nombre must not be blank");
        promos = promos == null ? List.of() : List.copyOf(promos);
        atributos = atributos == null ? SinAtributos.INSTANCIA : atributos;
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId, Boolean enStock,
                   Instant vistoEnStockAt, Instant stockChequeadoAt, List<PromoFinanciacion> promos,
                   boolean nombreProvisional, Atributos atributos, SegmentoRef segmento) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, enStock, vistoEnStockAt, stockChequeadoAt, promos, nombreProvisional,
             atributos, segmento, null);
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId, Boolean enStock,
                   Instant vistoEnStockAt, Instant stockChequeadoAt, List<PromoFinanciacion> promos,
                   boolean nombreProvisional, Atributos atributos) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, enStock, vistoEnStockAt, stockChequeadoAt, promos, nombreProvisional,
             atributos, null, null);
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId, Boolean enStock,
                   Instant vistoEnStockAt, Instant stockChequeadoAt, List<PromoFinanciacion> promos,
                   boolean nombreProvisional) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, enStock, vistoEnStockAt, stockChequeadoAt, promos, nombreProvisional,
             SinAtributos.INSTANCIA);
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId, Boolean enStock,
                   Instant vistoEnStockAt, Instant stockChequeadoAt, List<PromoFinanciacion> promos) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, enStock, vistoEnStockAt, stockChequeadoAt, promos, false);
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId, Boolean enStock,
                   Instant vistoEnStockAt, Instant stockChequeadoAt) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, enStock, vistoEnStockAt, stockChequeadoAt, List.of());
    }

    public Product(String sitio, String nombre, double precio, Double precioOriginal, String url,
                   String imagenUrl, String categoria, String genero, List<String> talles, MlScore ml,
                   String marca, String rubro, boolean gymrat, boolean marcaPremium, SenalCompra senal,
                   SenalFinanciacion finan, int cantidadUnidades, String subCategoria, String deporte,
                   VisualAttrs visual, Integer sitioCategoriaOrigenId) {
        this(sitio, nombre, precio, precioOriginal, url, imagenUrl, categoria, genero, talles, ml, marca,
             rubro, gymrat, marcaPremium, senal, finan, cantidadUnidades, subCategoria, deporte, visual,
             sitioCategoriaOrigenId, null, null, null, List.of());
    }

    public static ProductBuilder builder() {
        return new ProductBuilder()
                .ml(MlScore.EMPTY).marca("").rubro("indumentaria")
                .senal(SenalCompra.EMPTY).finan(SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria("").deporte("").visual(VisualAttrs.EMPTY)
                .atributos(SinAtributos.INSTANCIA);
    }

    @Override
    public int compareTo(Product o) { return Double.compare(this.precio, o.precio); }
    public String precioFormateado() { return String.format("%,.0f", precio); }
    public boolean tieneDescuento()  { return precioOriginal != null; }
    public boolean esTech()          { return "tecnologia".equals(rubro); }
    public boolean esGymrat()        { return gymrat; }
    public boolean esMarcaPremium()  { return marcaPremium; }
    public boolean esPack()          { return cantidadUnidades > 1; }

    public record MlScore(
            int          scoreP,
            List<String> badges,
            boolean      ofertaReal,
            String       tendencia,
            int          pctilCategoria,
            double       zScore,
            String       segment,
            String       segmento
    ) {
        public static final MlScore EMPTY =
            new MlScore(50, List.of(), false, "estable", 50, 0.0, "standard");

        public MlScore {
            segmento = segmento == null ? "" : segmento;
        }

        public MlScore(int scoreP, List<String> badges, boolean ofertaReal,
                       String tendencia, int pctilCategoria, double zScore, String segment) {
            this(scoreP, badges, ofertaReal, tendencia, pctilCategoria, zScore, segment, "");
        }

        public String badge() { return badges.isEmpty() ? "" : badges.get(0); }

        public MlScore(int scoreP, String badge, boolean ofertaReal,
                       String tendencia, int pctilCategoria, double zScore, String segment) {
            this(scoreP, StringUtils.isNotBlank(badge) ? List.of(badge) : List.of(),
                 ofertaReal, tendencia, pctilCategoria, zScore, segment);
        }

        public MlScore(int scoreP, String badge, boolean ofertaReal,
                       String tendencia, int pctilCategoria) {
            this(scoreP, badge, ofertaReal, tendencia, pctilCategoria, 0.0, "standard");
        }
    }

    public record SenalCompra(
            String senal,
            int    scoreCompra,
            ar.scraper.indices.Confianza confianzaDeflactor
    ) {
        public static final SenalCompra EMPTY =
                new SenalCompra("sin_datos", 50, ar.scraper.indices.Confianza.SIN_DATOS);

        public SenalCompra conConfianza(ar.scraper.indices.Confianza confianza) {
            return new SenalCompra(senal, scoreCompra, confianza);
        }
    }

    public record SenalFinanciacion(
            String senal,
            double ahorroReal,
            double vp,
            double cuota,
            int    cuotas,
            double recargoPct
    ) {
        public static final SenalFinanciacion EMPTY =
            new SenalFinanciacion("sin_datos", 0, 0, 0, 0, 0);
    }

    public record VisualAttrs(
            String fit,
            String estampado,
            String escote,
            String colorDominante
    ) {
        public static final VisualAttrs EMPTY = new VisualAttrs("", "", "", "");
    }
}

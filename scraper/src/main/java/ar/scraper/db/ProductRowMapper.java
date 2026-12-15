package ar.scraper.db;

import ar.scraper.classification.SiteClassification;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.model.TipoRef;
import ar.scraper.model.atributos.Atributos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.lang3.StringUtils;

final class ProductRowMapper {

    static final String COLUMNAS =
            "SELECT url,sitio,nombre,precio,precio_orig,imagen_url," +
            "categoria,genero,ml_score,ml_oferta,ml_tendencia," +
            "ml_segment,ml_zscore,ml_segmento,rubro,marca,gymrat,cantidad_unidades,sub_categoria,deporte," +
            "en_stock,visto_en_stock_at,stock_chequeado_at," +
            "seg_slug,seg_etiqueta,seg_capacidad,seg1_slug,seg1_etiqueta,seg2_slug,seg2_etiqueta," +
            "tipo_categoria,tipo_clave,tipo_etiqueta " +
            "FROM (SELECT productos.*, sg.slug AS ml_segmento, sp.slug AS seg_slug, sp.etiqueta AS seg_etiqueta, " +
            "sp.capacidad AS seg_capacidad, sp1.slug AS seg1_slug, sp1.etiqueta AS seg1_etiqueta, " +
            "sp2.slug AS seg2_slug, sp2.etiqueta AS seg2_etiqueta, tp.categoria AS tipo_categoria, " +
            "tp.clave AS tipo_clave, tp.etiqueta AS tipo_etiqueta FROM productos " +
            "LEFT JOIN segmento sg ON sg.id = productos.ml_segmento_id " +
            "LEFT JOIN segmento sp ON sp.id = productos.segmento_id " +
            "LEFT JOIN segmento sp1 ON sp1.id = sp.padre_id " +
            "LEFT JOIN segmento sp2 ON sp2.id = sp1.padre_id " +
            "LEFT JOIN tipo_producto tp ON tp.id = productos.tipo_producto_id) productos";

    private ProductRowMapper() {
    }

    static Product map(ResultSet rs, List<String> talles, List<String> badges,
                        SiteRegistry siteRegistry, Atributos atributos,
                        Product.VisualAttrs visual) throws SQLException {
        Product.MlScore ml = new Product.MlScore(
                rs.getInt("ml_score"),
                badges,
                rs.getBoolean("ml_oferta"),
                rs.getString("ml_tendencia") != null ? rs.getString("ml_tendencia") : "",
                rs.getInt("ml_score"),
                rs.getDouble("ml_zscore"),
                rs.getString("ml_segment") != null ? rs.getString("ml_segment") : "standard",
                rs.getString("ml_segmento")
        );

        String marca = rs.getString("marca");
        String rubro = rs.getString("rubro");
        boolean gymrat = rs.getBoolean("gymrat");
        String sitio = rs.getString("sitio");
        boolean marcaPremium = siteRegistry.esPremium(SiteClassification.sitioKey(sitio));
        int cantidadUnidades = rs.getInt("cantidad_unidades");
        if (cantidadUnidades < 1) cantidadUnidades = 1;
        String subCategoria = rs.getString("sub_categoria");
        String deporte = rs.getString("deporte");

        Double precioOrig = rs.getObject("precio_orig", Double.class);

        Boolean enStock = rs.getObject("en_stock", Boolean.class);
        OffsetDateTime visto = rs.getObject("visto_en_stock_at", OffsetDateTime.class);
        OffsetDateTime chequeado = rs.getObject("stock_chequeado_at", OffsetDateTime.class);

        return Product.builder()
                .sitio(sitio)
                .nombre(rs.getString("nombre"))
                .precio(rs.getDouble("precio"))
                .precioOriginal(precioOrig)
                .url(rs.getString("url"))
                .imagenUrl(rs.getString("imagen_url"))
                .categoria(rs.getString("categoria"))
                .genero(rs.getString("genero"))
                .talles(talles)
                .ml(ml)
                .marca(marca != null ? marca : "")
                .rubro(StringUtils.isNotBlank(rubro) ? rubro : "indumentaria")
                .gymrat(gymrat)
                .marcaPremium(marcaPremium)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(cantidadUnidades)
                .subCategoria(subCategoria != null ? subCategoria : "")
                .deporte(deporte != null ? deporte : "")
                .visual(visual)
                .enStock(enStock)
                .vistoEnStockAt(visto != null ? visto.toInstant() : null)
                .stockChequeadoAt(chequeado != null ? chequeado.toInstant() : null)
                .atributos(atributos)
                .segmento(segmento(rs))
                .tipo(tipo(rs))
                .build();
    }

    private static final Map<List<String>, TipoRef> TIPOS = new ConcurrentHashMap<>();

    private static TipoRef tipo(ResultSet rs) throws SQLException {
        String categoria = rs.getString("tipo_categoria");
        if (categoria == null) return null;
        List<String> clave = Arrays.asList(categoria, rs.getString("tipo_clave"), rs.getString("tipo_etiqueta"));
        return TIPOS.computeIfAbsent(clave, k -> new TipoRef(k.get(0) + "/" + k.get(1), k.get(2)));
    }

    private static final Map<List<String>, SegmentoRef> SEGMENTOS = new ConcurrentHashMap<>();

    private static SegmentoRef segmento(ResultSet rs) throws SQLException {
        String slug = rs.getString("seg_slug");
        if (slug == null) return null;
        List<String> clave = Arrays.asList(slug, rs.getString("seg_etiqueta"), rs.getString("seg_capacidad"),
                rs.getString("seg1_slug"), rs.getString("seg1_etiqueta"),
                rs.getString("seg2_slug"), rs.getString("seg2_etiqueta"));
        SegmentoRef cacheado = SEGMENTOS.get(clave);
        if (cacheado != null) return cacheado;
        List<SegmentoRef.Nodo> ruta = new ArrayList<>();
        if (clave.get(5) != null) ruta.add(new SegmentoRef.Nodo(clave.get(5), clave.get(6)));
        if (clave.get(3) != null) ruta.add(new SegmentoRef.Nodo(clave.get(3), clave.get(4)));
        ruta.add(new SegmentoRef.Nodo(slug, clave.get(1)));
        SegmentoRef nuevo = new SegmentoRef(slug, clave.get(1), clave.get(2), ruta);
        SEGMENTOS.putIfAbsent(clave, nuevo);
        return nuevo;
    }
}

package ar.scraper.db;

import ar.scraper.classification.SiteClassification;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

final class ProductRowMapper {

    static final String COLUMNAS =
            "SELECT url,sitio,nombre,precio,precio_orig,imagen_url," +
            "categoria,genero,ml_score,ml_oferta,ml_tendencia," +
            "ml_segment,ml_zscore,rubro,marca,gymrat,cantidad_unidades,sub_categoria,deporte," +
            "fit,estampado,escote,color_dominante,en_stock,visto_en_stock_at,stock_chequeado_at FROM productos";

    private ProductRowMapper() {
    }

    static Product map(ResultSet rs, List<String> talles, List<String> badges,
                        SiteRegistry siteRegistry, Atributos atributos) throws SQLException {
        Product.MlScore ml = new Product.MlScore(
                rs.getInt("ml_score"),
                badges,
                rs.getBoolean("ml_oferta"),
                rs.getString("ml_tendencia") != null ? rs.getString("ml_tendencia") : "",
                rs.getInt("ml_score"),
                rs.getDouble("ml_zscore"),
                rs.getString("ml_segment") != null ? rs.getString("ml_segment") : "standard"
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

        String fit = rs.getString("fit");
        String estampado = rs.getString("estampado");
        String escote = rs.getString("escote");
        String colorDominante = rs.getString("color_dominante");
        Product.VisualAttrs visual = new Product.VisualAttrs(
                fit != null ? fit : "",
                estampado != null ? estampado : "",
                escote != null ? escote : "",
                colorDominante != null ? colorDominante : "");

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
                .build();
    }
}

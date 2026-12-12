package ar.scraper.catalog;

import java.time.Instant;
import java.util.List;

public record CatalogFilter(
        List<String> talles,
        String genero,
        List<String> categorias,
        String q,
        String sitio,
        List<String> marcas,
        String badge,
        String segment,
        String rubro,
        Boolean gymrat,
        Boolean pack,
        Double precioMin,
        Double precioMax,
        List<String> subCategorias,
        String fit,
        String estampado,
        String escote,
        String colorDominante,
        List<String> excluirCategorias,
        String deporte,
        Instant excluirSinStockDesde,
        String segmento
) {

    public CatalogFilter(List<String> talles, String genero, List<String> categorias, String q, String sitio,
            List<String> marcas, String badge, String segment, String rubro, Boolean gymrat, Boolean pack,
            Double precioMin, Double precioMax, List<String> subCategorias, String fit, String estampado,
            String escote, String colorDominante, List<String> excluirCategorias, String deporte) {
        this(talles, genero, categorias, q, sitio, marcas, badge, segment, rubro, gymrat, pack, precioMin, precioMax,
                subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, null, null);
    }

    public CatalogFilter(List<String> talles, String genero, List<String> categorias, String q, String sitio,
            List<String> marcas, String badge, String segment, String rubro, Boolean gymrat, Boolean pack,
            Double precioMin, Double precioMax, List<String> subCategorias, String fit, String estampado,
            String escote, String colorDominante, List<String> excluirCategorias, String deporte,
            Instant excluirSinStockDesde) {
        this(talles, genero, categorias, q, sitio, marcas, badge, segment, rubro, gymrat, pack, precioMin, precioMax,
                subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte,
                excluirSinStockDesde, null);
    }

    public static CatalogFilter todo() {
        return new CatalogFilter(null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    public CatalogFilter conTalles(List<String> valores) {
        return new CatalogFilter(valores, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conMarcas(List<String> valores) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, valores, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conBadge(String valor) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, valor, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conGenero(String valor) {
        return new CatalogFilter(talles, valor, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conCategorias(List<String> valores) {
        return new CatalogFilter(talles, genero, valores, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conQ(String valor) {
        return new CatalogFilter(talles, genero, categorias, valor, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conRangoPrecio(Double min, Double max) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, min, max, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conPack(Boolean valor) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, valor, precioMin, precioMax, subCategorias, fit, estampado, escote, colorDominante, excluirCategorias, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conExcluirCategorias(List<String> valores) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote,
                colorDominante, valores, deporte, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conDeporte(String valor) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote,
                colorDominante, excluirCategorias, valor, excluirSinStockDesde, segmento);
    }

    public CatalogFilter conExcluirSinStock(Instant corte) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote,
                colorDominante, excluirCategorias, deporte, corte, segmento);
    }

    public CatalogFilter conSegmento(String valor) {
        return new CatalogFilter(talles, genero, categorias, q, sitio, marcas, badge, segment,
                rubro, gymrat, pack, precioMin, precioMax, subCategorias, fit, estampado, escote,
                colorDominante, excluirCategorias, deporte, excluirSinStockDesde, valor);
    }
}

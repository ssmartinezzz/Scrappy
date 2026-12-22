package ar.scraper.catalog;

import java.util.List;
import java.util.Map;

public record Facets(
        Map<String, Long> talles,
        Map<String, Long> generos,
        Map<String, Long> categorias,
        Map<String, Long> marcas,
        Map<String, Long> badges,
        Map<String, Long> subCategorias,
        Map<String, Long> fits,
        Map<String, Long> estampados,
        Map<String, Long> escotes,
        Map<String, Long> colorDominantes,
        Map<String, Long> deportes,
        List<SegmentoFaceta> segmentos,
        List<CategoriaFaceta> arbolCategorias,
        List<FranjaDePrecio> precios
) {
    public Facets(Map<String, Long> talles, Map<String, Long> generos,
                  Map<String, Long> categorias, Map<String, Long> marcas,
                  Map<String, Long> badges, Map<String, Long> subCategorias,
                  Map<String, Long> fits, Map<String, Long> estampados, Map<String, Long> escotes,
                  Map<String, Long> colorDominantes, Map<String, Long> deportes,
                  List<SegmentoFaceta> segmentos) {
        this(talles, generos, categorias, marcas, badges, subCategorias,
             fits, estampados, escotes, colorDominantes, deportes, segmentos, List.of(), List.of());
    }

    public Facets(Map<String, Long> talles, Map<String, Long> generos,
                  Map<String, Long> categorias, Map<String, Long> marcas,
                  Map<String, Long> badges, Map<String, Long> subCategorias) {
        this(talles, generos, categorias, marcas, badges, subCategorias,
             Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    public Facets(Map<String, Long> talles, Map<String, Long> generos,
                  Map<String, Long> categorias, Map<String, Long> marcas,
                  Map<String, Long> badges, Map<String, Long> subCategorias,
                  Map<String, Long> fits, Map<String, Long> estampados, Map<String, Long> escotes,
                  Map<String, Long> colorDominantes, Map<String, Long> deportes) {
        this(talles, generos, categorias, marcas, badges, subCategorias,
             fits, estampados, escotes, colorDominantes, deportes, List.of());
    }
}

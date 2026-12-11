package ar.scraper.catalog;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ProductPort {

    Optional<Product> obtenerProducto(String url);

    Optional<Product> obtenerProductoPorKey(String key);

    List<Product> cargarProductos();

    List<Product> cargarProductosPorUrl(java.util.Collection<String> urls);

    Map<String, Integer> origenDeCategoriaDelSitioPorUrl();

    Map<String, ClasificacionBloqueada> cargarClasificacionBloqueada();

    boolean estaBloqueado(String url);

    boolean esProductoActivo(String url);

    long contarEmbeddings();

    UpsertStats upsertProductos(List<Product> productos);

    UpsertStats upsertProductos(List<Product> productos, ar.scraper.scrape.CorridaEnCurso corrida);

    UpsertStats upsertProductos(List<Product> productos, ar.scraper.scrape.CorridaEnCurso corrida,
                                java.util.Set<String> sitiosParciales);

    UpsertStats upsertProductos(List<Product> productos, ar.scraper.scrape.CorridaEnCurso corrida,
                                java.util.Set<String> sitiosParciales,
                                ar.scraper.model.promo.PromosDeCorrida promos);

    UpsertStats upsertProductos(List<Product> productos, ar.scraper.scrape.CorridaEnCurso corrida,
                                java.util.Set<String> sitiosParciales,
                                ar.scraper.model.promo.PromosDeCorrida promos,
                                com.fasterxml.jackson.databind.JsonNode segmentosStats);

    UpsertStats upsertParcial(List<Product> productos);

    UpsertStats upsertParcial(String sitio, List<Product> productos,
                              List<ar.scraper.model.SitioCategoriaNodo> arbolDeCategorias);

    void actualizarCategoria(String url, String nuevaCategoria);

    int actualizarMl(List<Product> productos);

    int actualizarMl(List<Product> productos, com.fasterxml.jackson.databind.JsonNode segmentosStats);

    Set<String> actualizarNormalizaciones(List<Normalizacion> filas);

    void compactarTrasEscrituraMasiva();

    void marcarDescontinuado(String url);

    void limpiarProductos();

    boolean aplicarReclasificacionAuditada(String url, String categoria, String marca,
                                           String genero, List<String> talles, String subCategoria,
                                           Product previo, String actor);
}

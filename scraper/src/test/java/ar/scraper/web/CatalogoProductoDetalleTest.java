package ar.scraper.web;

import ar.scraper.web.support.Wire;

import ar.scraper.indices.IndiceService;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.catalog.HistorialPort;
import ar.scraper.catalog.ProductKey;
import ar.scraper.catalog.ProductPort;
import ar.scraper.config.ScraperConfig;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@Epic("REST API")
@Feature("Catálogo")
@DisplayName("CatalogoController — GET /api/producto (detalle + historial)")
class CatalogoProductoDetalleTest {

    private static final String URL = "https://site.com/remera-negra";
    private static final String KEY = ProductKey.of(URL);

    private ScraperService service;
    private HistorialPort historial;
    private ProductPort productos;
    private CatalogoController controller;
    private TendenciasController tendencias;
    private ar.scraper.catalog.GrupoStatsPort grupos;
    private ar.scraper.catalog.SegmentoStatsPort segmentos;

    @BeforeEach
    void setUp() {
        service   = mock(ScraperService.class);
        historial = mock(HistorialPort.class);
        productos = mock(ProductPort.class);
        grupos = mock(ar.scraper.catalog.GrupoStatsPort.class);
        segmentos = mock(ar.scraper.catalog.SegmentoStatsPort.class);
        controller = new CatalogoController(service, mock(ar.scraper.financiacion.PresetPort.class), historial,
                mock(ar.scraper.catalog.CatalogQueryPort.class), productos,
                mock(ScraperConfig.class), mock(IndiceService.class), ar.scraper.catalog.PoliticaStock.porDefecto(),
                ar.scraper.catalog.PromoQueryPort.VACIO, grupos, segmentos);
        tendencias = new TendenciasController(service, mock(ar.scraper.ml.CategoriaStatsPort.class), historial, mock(ResultAggregator.class));
    }

    private Product producto() {
        return Product.builder()
                .sitio("Freres")
                .nombre("Remera Negra")
                .precio(15990)
                .precioOriginal(19990.0)
                .url(URL)
                .imagenUrl("https://img.example/r.jpg")
                .categoria("Remera")
                .genero("hombre")
                .talles(List.of("M", "L"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }

    private static Map<String, Object> punto(String fecha, double precio) {
        return Map.of("fecha", fecha, "precio", precio);
    }

    @Test
    @Story("404 cuando el producto no existe")
    void unknownProductIsA404() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.empty());

        var resp = Wire.answer(() -> controller.productoDetalle(KEY));

        assertThat(resp.getStatusCode().value()).isEqualTo(404);
        verify(historial, never()).cargarHistorial(anyString());
    }

    @Test
    @Story("un producto sin historial igual renderiza")
    void productWithoutHistoryStillReturnsTheProduct() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of());

        var resp = controller.productoDetalle(KEY);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        JsonNode body = Wire.data(resp);
        assertThat(body.path("producto").path("nombre").asText()).isEqualTo("Remera Negra");
        assertThat(body.path("producto").path("url").asText()).isEqualTo(URL);
        assertThat(body.path("historial").path("puntos")).isEmpty();
    }

    @Test
    @Story("un solo punto tampoco alcanza para stats, pero no rompe")
    void aSinglePointYieldsNoStatsButStillRenders() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of(punto("2026-05-20", 15990)));

        JsonNode body = Wire.data(controller.productoDetalle(KEY));

        assertThat(body.path("historial").path("puntos")).hasSize(1);
        assertThat(body.path("historial").has("min")).isFalse();
    }

    @Test
    @Story("producto + puntos + stats en una sola respuesta")
    void productAndHistoryComeBackTogether() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of(
                punto("2026-05-20", 20000),
                punto("2026-05-28", 15000),
                punto("2026-06-04", 16000)));

        JsonNode body = Wire.data(controller.productoDetalle(KEY));
        JsonNode hist = body.path("historial");

        assertThat(body.path("producto").path("precio").asDouble()).isEqualTo(15990);
        assertThat(body.path("producto").path("sitio").asText()).isEqualTo("Freres");
        assertThat(hist.path("puntos")).hasSize(3);
        assertThat(hist.path("puntos").get(0).path("fecha").asText()).isEqualTo("2026-05-20");
        assertThat(hist.path("min").asDouble()).isEqualTo(15000);
        assertThat(hist.path("max").asDouble()).isEqualTo(20000);
        assertThat(hist.path("deltaPct").asDouble()).isEqualTo(-20.0);
    }

    @Test
    @Story("la respuesta trae el handle, para que el frontend pueda re-linkear")
    void theResponseCarriesTheShortHandle() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of());

        JsonNode body = Wire.data(controller.productoDetalle(KEY));

        assertThat(body.path("producto").path("key").asText()).isEqualTo(KEY);
        assertThat(KEY).hasSize(16);
    }

    @Test
    @Story("/api/historial sigue devolviendo 204 sin historial")
    void theOlderHistorialEndpointKeepsIts204() {
        when(historial.cargarHistorial(URL)).thenReturn(List.of());

        assertThat(tendencias.historial(URL).getStatusCode().value()).isEqualTo(204);
    }

    @Test
    @Story("/api/historial sigue devolviendo los mismos puntos y stats")
    void theOlderHistorialEndpointKeepsItsShape() {
        when(historial.cargarHistorial(URL)).thenReturn(List.of(
                punto("2026-05-20", 20000),
                punto("2026-06-04", 16000)));

        JsonNode body = Wire.data(tendencias.historial(URL));

        assertThat(body.path("puntos")).hasSize(2);
        assertThat(body.path("min").asDouble()).isEqualTo(16000);
        assertThat(body.path("deltaPct").asDouble()).isEqualTo(-20.0);
    }

    private Product productoConGrupo(String grupo) {
        return producto().toBuilder()
                .ml(new Product.MlScore(60, List.of(), false, "estable", 30, -0.4, "standard", grupo)).build();
    }

    @Test
    @Story("el detalle trae las stats del grupo con el que se puntuó el producto")
    void theDetailCarriesTheStatsOfItsGroup() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(productoConGrupo("remera|compresion|Hombre")));
        when(historial.cargarHistorial(URL)).thenReturn(List.of());
        when(grupos.paraGrupos(anyCollection())).thenReturn(Map.of("remera|compresion|Hombre",
                new ar.scraper.catalog.GrupoStats("Remera · Compresión · Hombre", 25, 52000, 51000, 50000, 9000,
                        17.3, 45000, 58000, 13000, 6000, 25500, 77500)));

        JsonNode body = Wire.data(controller.productoDetalle(KEY));

        assertThat(body.path("producto").path("ml").path("grupo").asText()).isEqualTo("remera|compresion|Hombre");
        JsonNode g = body.path("grupoStats");
        assertThat(g.path("etiqueta").asText()).isEqualTo("Remera · Compresión · Hombre");
        assertThat(g.path("n").asInt()).isEqualTo(25);
        assertThat(g.path("median").asLong()).isEqualTo(51000);
        assertThat(g.path("fence_high").asLong()).isEqualTo(77500);
    }

    @Test
    @Story("sin grupo, o con un grupo sin fila, grupoStats no aparece")
    void withoutAGroupRowTheFieldIsAbsent() {
        when(historial.cargarHistorial(URL)).thenReturn(List.of());
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        assertThat(Wire.data(controller.productoDetalle(KEY)).has("grupoStats")).isFalse();
        verify(grupos, never()).paraGrupos(anyCollection());

        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(productoConGrupo("remera")));
        when(grupos.paraGrupos(anyCollection())).thenReturn(Map.of());
        assertThat(Wire.data(controller.productoDetalle(KEY)).has("grupoStats")).isFalse();
    }

    private static final String SLUG_HOJA = "almacenamiento/nvme/1tb";

    private Product productoConSegmento() {
        var ruta = List.of(
                new ar.scraper.model.SegmentoRef.Nodo("almacenamiento", "Almacenamiento"),
                new ar.scraper.model.SegmentoRef.Nodo("almacenamiento/nvme", "Almacenamiento · NVMe"),
                new ar.scraper.model.SegmentoRef.Nodo(SLUG_HOJA, "Almacenamiento · NVMe · 1 TB"));
        return producto().toBuilder()
                .ml(new Product.MlScore(60, List.of(), false, "estable", 30, -0.4, "standard", "", "almacenamiento/nvme"))
                .segmento(new ar.scraper.model.SegmentoRef(SLUG_HOJA, "Almacenamiento · NVMe · 1 TB", "1tb", ruta))
                .build();
    }

    @Test
    @Story("el detalle trae el segmento del producto con su ruta de raiz a hoja")
    void theDetailCarriesTheProductSegmentAndItsPath() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(productoConSegmento()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of());

        JsonNode segmento = Wire.data(controller.productoDetalle(KEY)).path("producto").path("segmento");

        assertThat(segmento.path("slug").asText()).isEqualTo(SLUG_HOJA);
        assertThat(segmento.path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe · 1 TB");
        assertThat(segmento.path("ruta")).hasSize(3);
        assertThat(segmento.path("ruta").get(0).path("slug").asText()).isEqualTo("almacenamiento");
        assertThat(segmento.path("ruta").get(2).path("slug").asText()).isEqualTo(SLUG_HOJA);
    }

    @Test
    @Story("el detalle trae las stats del segmento contra el que se puntuo el producto")
    void theDetailCarriesTheStatsOfTheScoredSegment() {
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(productoConSegmento()));
        when(historial.cargarHistorial(URL)).thenReturn(List.of());
        when(segmentos.paraSegmentos(anyCollection())).thenReturn(Map.of("almacenamiento/nvme",
                new ar.scraper.catalog.SegmentoConStats("Almacenamiento · NVMe", new ar.scraper.catalog.SegmentoStats(
                        51, 340000, 339990, 330000, 90000, 26.54, 280000, 410000, 130000, 60000, 85000, 605000))));

        JsonNode body = Wire.data(controller.productoDetalle(KEY));

        assertThat(body.path("producto").path("ml").path("segmento").asText()).isEqualTo("almacenamiento/nvme");
        JsonNode stats = body.path("segmentoStats");
        assertThat(stats.path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe");
        assertThat(stats.path("n").asInt()).isEqualTo(51);
        assertThat(stats.path("median").asLong()).isEqualTo(339990);
        assertThat(stats.path("cv").asDouble()).isEqualTo(26.5);
        assertThat(stats.path("fence_high").asLong()).isEqualTo(605000);
    }

    @Test
    @Story("sin segmento, o con un segmento sin stats, los campos no aparecen")
    void withoutASegmentTheFieldsAreAbsent() {
        when(historial.cargarHistorial(URL)).thenReturn(List.of());
        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(producto()));
        JsonNode sinSegmento = Wire.data(controller.productoDetalle(KEY));
        assertThat(sinSegmento.has("segmentoStats")).isFalse();
        assertThat(sinSegmento.path("producto").has("segmento")).isFalse();
        verify(segmentos, never()).paraSegmentos(anyCollection());

        when(productos.obtenerProductoPorKey(KEY)).thenReturn(Optional.of(productoConSegmento()));
        when(segmentos.paraSegmentos(anyCollection())).thenReturn(Map.of());
        assertThat(Wire.data(controller.productoDetalle(KEY)).has("segmentoStats")).isFalse();
    }
}

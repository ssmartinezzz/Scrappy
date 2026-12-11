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

    @BeforeEach
    void setUp() {
        service   = mock(ScraperService.class);
        historial = mock(HistorialPort.class);
        productos = mock(ProductPort.class);
        grupos = mock(ar.scraper.catalog.GrupoStatsPort.class);
        controller = new CatalogoController(service, mock(ar.scraper.financiacion.PresetPort.class), historial,
                mock(ar.scraper.catalog.CatalogQueryPort.class), productos,
                mock(ScraperConfig.class), mock(IndiceService.class), ar.scraper.catalog.PoliticaStock.porDefecto(),
                ar.scraper.catalog.PromoQueryPort.VACIO, grupos);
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
}

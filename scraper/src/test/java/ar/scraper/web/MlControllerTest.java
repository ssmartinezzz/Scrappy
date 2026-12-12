package ar.scraper.web;

import ar.scraper.web.support.Wire;


import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.Facets;
import ar.scraper.catalog.ProductPort;
import ar.scraper.db.DatabaseService;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.PythonRunner.TrainingStatus;
import ar.scraper.scrape.ScraperStatus;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@Epic("REST API")
@Feature("Tendencias / ML Ops")
@Story("ML ops")
@DisplayName("MlController — ML ops endpoints")
class MlControllerTest {

    private ScraperService service;
    private ResultAggregator aggregator;
    private DatabaseService db;
    private ProductPort productPort;
    private PythonRunner pythonRunner;
    private MlController controller;

    @BeforeEach
    void setUp() {
        wireController();
    }

    @Step("Wire MlController with mocked collaborators")
    private void wireController() {
        service               = mock(ScraperService.class);
        aggregator            = mock(ResultAggregator.class);
        db                    = mock(DatabaseService.class);
        productPort           = mock(ProductPort.class);
        when(db.productos()).thenReturn(productPort);
        pythonRunner          = mock(PythonRunner.class);
        controller = new MlController(service, db.mlOutput(), db.productos(), aggregator, pythonRunner,
                new MlEstadoView(service, db.productos(), pythonRunner));
    }

    @Test
    void mlEstadoReturnsTrainingStatusFields() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(new TrainingStatus(false, "idle", 0, "", null));

        var resp = controller.mlEstado();
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.has("hasTextModel")).isTrue();
        assertThat(body.has("hasImageModel")).isTrue();
        assertThat(body.path("training").get("running").asBoolean()).isFalse();
        assertThat(body.path("training").get("phase").asText()).isEqualTo("idle");
    }

    @Test
    void mlEstadoReturnsRunningWhenTrainingInProgress() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(new TrainingStatus(true, "training", 45, "Epoch 4/8", "2026-01-01T10:00"));

        var resp = controller.mlEstado();
        JsonNode body = Wire.data(resp);

        assertThat(body.path("training").get("running").asBoolean()).isTrue();
        assertThat(body.path("training").get("pct").asInt()).isEqualTo(45);
        assertThat(body.path("training").get("phase").asText()).isEqualTo("training");
    }

    @Test
    void mlEstadoReturnsEmbeddingsCountAndCoverage() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(new TrainingStatus(false, "idle", 0, "", null));
        when(productPort.contarEmbeddings()).thenReturn(75L);
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        List<Product> productos = new java.util.ArrayList<>();
        for (int i = 0; i < 100; i++) {
            productos.add(Product.builder()
                    .sitio("Sitio")
                    .nombre("Producto " + i)
                    .precio(1000.0)
                    .precioOriginal(null)
                    .url("https://site.com/" + i)
                    .imagenUrl("")
                    .categoria("Remera")
                    .genero("unisex")
                    .talles(List.of())
                    .build());
        }
        var result = new AggregatedResult(productos, Map.of(), Map.of(), facets, 0, 0);
        when(service.getLastResult()).thenReturn(result);

        var resp = controller.mlEstado();
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.has("hasTextModel")).isTrue();
        assertThat(body.path("training").get("phase").asText()).isEqualTo("idle");
        assertThat(body.get("embeddingsCount").asLong()).isEqualTo(75L);
        assertThat(body.get("totalProductos").asInt()).isEqualTo(100);
        assertThat(body.get("coveragePct").asDouble()).isEqualTo(75.0);
    }

    @Test
    void mlEstadoReturnsZeroCoverageWhenNoDataLoaded() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(TrainingStatus.idle());
        when(productPort.contarEmbeddings()).thenReturn(0L);
        when(service.getLastResult()).thenReturn(null);

        var resp = controller.mlEstado();
        JsonNode body = Wire.data(resp);

        assertThat(body.get("embeddingsCount").asLong()).isEqualTo(0L);
        assertThat(body.get("totalProductos").asInt()).isEqualTo(0);
        assertThat(body.get("coveragePct").asDouble()).isEqualTo(0.0);
    }

    @Test
    void mlEstadoReportsEmbeddingMacroPhaseFromSequencingEntrypoint() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(new TrainingStatus(true, "embedding", 70, "35/50", "2026-01-01T10:00"));
        when(productPort.contarEmbeddings()).thenReturn(35L);
        when(service.getLastResult()).thenReturn(null);

        var resp = controller.mlEstado();
        JsonNode body = Wire.data(resp);

        assertThat(body.path("training").get("phase").asText()).isEqualTo("embedding");
        assertThat(body.path("training").get("running").asBoolean()).isTrue();
    }

    @Test
    void mlResultadoReturnsDoneTrueWhenTrainingFinished() {
        when(pythonRunner.getTrainingStatus())
                .thenReturn(new TrainingStatus(false, "done", 100, "Completado", "2026-01-01T10:00"));

        var resp = controller.mlResultado();
        JsonNode body = Wire.data(resp);

        assertThat(body.get("done").asBoolean()).isTrue();
        assertThat(body.get("running").asBoolean()).isFalse();
        assertThat(body.get("phase").asText()).isEqualTo("done");
    }

    @Test
    void mlResultadoReturnsDoneFalseWhenIdle() {
        when(pythonRunner.getTrainingStatus()).thenReturn(TrainingStatus.idle());

        var resp = controller.mlResultado();
        JsonNode body = Wire.data(resp);

        assertThat(body.get("done").asBoolean()).isFalse();
        assertThat(body.get("phase").asText()).isEqualTo("idle");
    }

    @Test
    void mlEntrenarReturns400WhenTrainingAlreadyRunning() {
        when(pythonRunner.isTrainingRunning()).thenReturn(true);

        var resp = Wire.answer(() -> controller.mlEntrenar(false, 8));
        JsonNode error = Wire.error(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
        assertThat(error.get("code").asText()).isEqualTo("ml_en_curso");
        assertThat(error.get("message").asText()).contains("curso");
        verify(pythonRunner, never())
                .construirIndiceVisualEnBackground(anyBoolean(), anyBoolean(), anyInt(), anyBoolean());
    }

    @Test
    void mlEntrenarReturnsStartedWhenIdle() {
        when(pythonRunner.isTrainingRunning()).thenReturn(false);
        when(pythonRunner.construirIndiceVisualEnBackground(anyBoolean(), anyBoolean(), anyInt(), anyBoolean()))
                .thenReturn(true);

        var resp = controller.mlEntrenar(false, 8);
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.get("status").asText()).isEqualTo("started");
        verify(pythonRunner).construirIndiceVisualEnBackground(eq(true), eq(false), eq(8), eq(true));
        verify(pythonRunner, never()).entrenarEnBackground(anyBoolean(), anyBoolean(), anyInt());
    }

    @Test
    void mlEntrenarReturns409WhenLosingTheStartRace() {
        when(pythonRunner.isTrainingRunning()).thenReturn(false);
        when(pythonRunner.construirIndiceVisualEnBackground(anyBoolean(), anyBoolean(), anyInt(), anyBoolean()))
                .thenReturn(false);

        var resp = Wire.answer(() -> controller.mlEntrenar(false, 8));
        JsonNode error = Wire.error(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(error.get("code").asText()).isEqualTo("ml_en_curso");
        assertThat(error.get("message").asText()).contains("curso");
    }

    @Test
    void mlEntrenarDoesNotBlockOnConstruirIndiceVisualEnBackgroundCall() {
        when(pythonRunner.isTrainingRunning()).thenReturn(false);
        when(pythonRunner.construirIndiceVisualEnBackground(anyBoolean(), anyBoolean(), anyInt(), anyBoolean()))
                .thenReturn(true);

        long start = System.nanoTime();
        var resp = controller.mlEntrenar(true, 8);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(elapsedMs).isLessThan(500);
        verify(pythonRunner).construirIndiceVisualEnBackground(eq(true), eq(true), eq(8), eq(true));
    }

    @Test
    void mlAplicarReturns400WhenNoDataLoaded() {
        when(service.getLastResult()).thenReturn(null);

        var resp = Wire.answer(() -> controller.mlAplicar());
        JsonNode error = Wire.error(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
        assertThat(error.get("code").asText()).isEqualTo("solicitud_invalida");
        assertThat(error.get("message").asText()).contains("scraping");
    }

    @Test
    void mlAplicarReturnsStartedWhenDataExists() {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        var result = new AggregatedResult(List.of(), Map.of(), Map.of(), facets, 0, 0);
        when(service.getLastResult()).thenReturn(result);

        var resp = controller.mlAplicar();
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.get("status").asText()).isEqualTo("started");
    }

    @Test
    void mlAplicarPersistsTheEnrichedMlFieldsSoTheDbReadsSeeThem() throws Exception {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        var crudo = ar.scraper.model.Product.builder().sitio("Sitio").nombre("Remera").precio(1000.0).url("https://s.com/a").categoria("Remera").build();
        var enriquecido = ar.scraper.model.Product.builder().sitio("Sitio").nombre("Remera").precio(1000.0).url("https://s.com/a").categoria("Remera").build();
        when(service.getLastResult()).thenReturn(new AggregatedResult(List.of(crudo), Map.of(), Map.of(), facets, 0, 0));
        var enricher = mock(ar.scraper.ml.MlEnricher.class);
        when(aggregator.getMlEnricher()).thenReturn(enricher);
        var mlOut = new com.fasterxml.jackson.databind.ObjectMapper().readTree("{}");
        when(pythonRunner.ejecutarEscribiendo(any())).thenReturn(mlOut);
        when(enricher.enriquecer(any(), any())).thenReturn(List.of(enriquecido));

        controller.mlAplicar();

        verify(productPort, timeout(2000)).actualizarMl(List.of(enriquecido), Map.of());
        verify(aggregator, timeout(2000)).persistirStatsDePrecio(mlOut);
    }

    @Test
    void mlAplicarReturns409WhileAScrapeIsRunning() {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        when(service.getLastResult()).thenReturn(new AggregatedResult(List.of(), Map.of(), Map.of(), facets, 0, 0));
        when(service.getStatus()).thenReturn(ScraperStatus.RUNNING);

        var resp = Wire.answer(() -> controller.mlAplicar());
        JsonNode error = Wire.error(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(error.get("code").asText()).isEqualTo("scrape_en_curso");
        assertThat(error.get("message").asText()).contains("scraping");
        verify(pythonRunner, never()).ejecutarEscribiendo(any());
    }

    @Test
    void mlAplicarReturns409WhenAnotherScoringRunIsInFlight() {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        when(service.getLastResult()).thenReturn(new AggregatedResult(List.of(), Map.of(), Map.of(), facets, 0, 0));
        when(pythonRunner.isScoringEnCurso()).thenReturn(true);

        var resp = Wire.answer(() -> controller.mlAplicar());
        JsonNode error = Wire.error(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(error.get("code").asText()).isEqualTo("ml_en_curso");
        assertThat(error.get("message").asText()).contains("ML");
        verify(pythonRunner, never()).ejecutarEscribiendo(any());
    }

    @Test
    void mlRenormalizarDelegatesToTheServiceAndReturnsResult() {
        when(service.renormalizarCatalogo()).thenReturn(Map.of("refinados", 5));

        var resp = controller.mlRenormalizar();

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        verify(service).renormalizarCatalogo();
        verify(aggregator, never()).renormalizarCatalogo();
    }

    @Test
    void mlRenormalizarAnswers409WhenTheServiceRefusesTheTurn() {
        when(service.renormalizarCatalogo()).thenThrow(new ar.scraper.api.ApiException(
                org.springframework.http.HttpStatus.CONFLICT, "scrape_en_curso", "Hay un scraping en curso."));

        var resp = Wire.answer(() -> controller.mlRenormalizar());

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(Wire.error(resp).get("code").asText()).isEqualTo("scrape_en_curso");
    }

    @Test
    void mlRenormalizarAnswers409WhenScoringIsBusy() {
        when(service.renormalizarCatalogo()).thenThrow(new ar.scraper.api.ApiException(
                org.springframework.http.HttpStatus.CONFLICT, "ml_en_curso", "Ya hay una corrida del pipeline ML."));

        var resp = Wire.answer(() -> controller.mlRenormalizar());

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(Wire.error(resp).get("code").asText()).isEqualTo("ml_en_curso");
    }
}

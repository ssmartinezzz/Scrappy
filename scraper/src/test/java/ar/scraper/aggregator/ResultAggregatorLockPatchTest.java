package ar.scraper.aggregator;

import ar.scraper.catalog.ClasificacionBloqueada;
import ar.scraper.catalog.ProductPort;
import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.ml.FinanciacionEnricher;
import ar.scraper.ml.MlEnricher;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.SenalEnricher;
import ar.scraper.model.Product;
import ar.scraper.model.ScrapeResult;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Epic("Aggregation & Grouping")
@Feature("Manual classification lock")
@DisplayName("ResultAggregator — aplicarBloqueos patches the in-memory pipeline")
class ResultAggregatorLockPatchTest {

    private NormalizerService    normalizer;
    private PythonRunner         pythonRunner;
    private MlEnricher           mlEnricher;
    private SenalEnricher        senalEnricher;
    private FinanciacionEnricher financiacionEnricher;
    private MlOutputPort             mlOutput;
    private CategoriaStatsPort       categoriaStats;
    private ProductPort          productos;
    private ResultAggregator     aggregator;

    @BeforeEach
    void setUp() {
        wireAggregator();
    }

    @Step("Wire ResultAggregator with mocked collaborators")
    private void wireAggregator() {
        normalizer           = mock(NormalizerService.class);
        pythonRunner         = mock(PythonRunner.class);
        mlEnricher           = mock(MlEnricher.class);
        senalEnricher        = mock(SenalEnricher.class);
        financiacionEnricher = mock(FinanciacionEnricher.class);
        mlOutput                          = mock(MlOutputPort.class);
        categoriaStats                    = mock(CategoriaStatsPort.class);
        productos            = mock(ProductPort.class);

        when(mlEnricher.productosParaMl(anyList())).thenReturn(out -> { });
        when(pythonRunner.ejecutarEscribiendo(any())).thenReturn(null);
        when(senalEnricher.enriquecer(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(financiacionEnricher.enriquecer(anyList())).thenAnswer(inv -> inv.getArgument(0));

        aggregator = new ResultAggregator(
                normalizer, pythonRunner, mlEnricher, senalEnricher, financiacionEnricher,
                mlOutput, categoriaStats,
                productos);
    }

    private static Product producto(String url, String categoria, String subCategoria,
                                     String marca, String genero, String rubro) {
        return Product.builder()
                .sitio("freres")
                .nombre("Producto " + url)
                .precio(15000)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro(rubro)
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria(subCategoria)
                .build();
    }

    @Test
    @DisplayName("aplicarBloqueos overrides categoria/subCategoria/marca/genero/rubro for a locked product")
    void aplicarBloqueosOverridesLockedFieldsOnly() {
        Product locked = producto("http://test.com/locked", "Zapatilla", "running", "Nike", "hombre", "indumentaria");
        ClasificacionBloqueada bloqueo =
                new ClasificacionBloqueada("Buzo", "urbano", "Adidas", "mujer", "indumentaria");

        List<Product> patched = ResultAggregator.aplicarBloqueos(
                List.of(locked), Map.of("http://test.com/locked", bloqueo));

        assertThat(patched).hasSize(1);
        Product result = patched.get(0);
        assertThat(result.categoria()).isEqualTo("Buzo");
        assertThat(result.subCategoria()).isEqualTo("urbano");
        assertThat(result.marca()).isEqualTo("Adidas");
        assertThat(result.genero()).isEqualTo("mujer");
        assertThat(result.rubro()).isEqualTo("indumentaria");
        assertThat(result.url()).isEqualTo(locked.url());
        assertThat(result.precio()).isEqualTo(locked.precio());
        assertThat(result.talles()).isEqualTo(locked.talles());
    }

    @Test
    @DisplayName("aplicarBloqueos leaves an unlocked product's classification unchanged")
    void aplicarBloqueosLeavesUnlockedProductUnchanged() {
        Product unlocked = producto("http://test.com/unlocked", "Zapatilla", "running", "Nike", "hombre", "indumentaria");

        List<Product> patched = ResultAggregator.aplicarBloqueos(
                List.of(unlocked), Map.of("http://test.com/other", new ClasificacionBloqueada("Buzo", "urbano", "Adidas", "mujer", "indumentaria")));

        assertThat(patched).hasSize(1);
        assertThat(patched.get(0).categoria()).isEqualTo("Zapatilla");
        assertThat(patched.get(0).marca()).isEqualTo("Nike");
    }

    @Test
    @DisplayName("aplicarBloqueos with a null or empty lock map returns the list unchanged")
    void aplicarBloqueosWithNullOrEmptyMapIsANoOp() {
        Product p = producto("http://test.com/x", "Zapatilla", "running", "Nike", "hombre", "indumentaria");

        assertThat(ResultAggregator.aplicarBloqueos(List.of(p), null)).containsExactly(p);
        assertThat(ResultAggregator.aplicarBloqueos(List.of(p), Map.of())).containsExactly(p);
    }

    @Test
    @DisplayName("locked classification reaches ML input (before scoring) and lands in the returned AggregatedResult")
    void lockedClassificationReachesMlInputAndTheFinalResult() {
        String url = "http://test.com/locked-e2e";
        Product raw = producto(url, "Zapatilla", "running", "Nike", "hombre", "indumentaria");
        ScrapeResult scrapeResult = new ScrapeResult("freres", List.of(raw), null, 10);

        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(productos.cargarClasificacionBloqueada()).thenReturn(
                Map.of(url, new ClasificacionBloqueada("Buzo", "urbano", "Adidas", "mujer", "indumentaria")));

        when(mlEnricher.enriquecer(anyList(), any())).thenAnswer(inv -> inv.getArgument(0));

        ResultAggregator.AggregatedResult result = aggregator.agregar(List.of(scrapeResult));

        ArgumentCaptor<List<Product>> serializados = ArgumentCaptor.forClass(List.class);
        verify(mlEnricher).productosParaMl(serializados.capture());
        assertThat(serializados.getValue()).hasSize(1);
        assertThat(serializados.getValue().get(0).categoria()).isEqualTo("Buzo");

        assertThat(result.productos()).hasSize(1);
        Product finalProduct = result.productos().get(0);
        assertThat(finalProduct.categoria()).isEqualTo("Buzo");
        assertThat(finalProduct.subCategoria()).isEqualTo("urbano");
        assertThat(finalProduct.marca()).isEqualTo("Adidas");
        assertThat(finalProduct.genero()).isEqualTo("mujer");

        assertThat(result.facets().categorias()).containsEntry("Buzo", 1L);
        assertThat(result.facets().categorias()).doesNotContainKey("Zapatilla");
    }

    @Test
    @DisplayName("locked classification survives a stage-1b visual override (applied AGAIN after enriquecer)")
    void lockedClassificationSurvivesStage1bOverride() {
        String url = "http://test.com/locked-stage1b";
        Product raw = producto(url, "Zapatilla", "running", "Nike", "hombre", "indumentaria");
        ScrapeResult scrapeResult = new ScrapeResult("freres", List.of(raw), null, 10);

        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(productos.cargarClasificacionBloqueada()).thenReturn(
                Map.of(url, new ClasificacionBloqueada("Buzo", "urbano", "Adidas", "mujer", "indumentaria")));

        Product overriddenByStage1b = producto(url, "Pantalón", "trekking", "Puma", "unisex", "tecnologia");
        when(mlEnricher.enriquecer(anyList(), any())).thenReturn(List.of(overriddenByStage1b));

        ResultAggregator.AggregatedResult result = aggregator.agregar(List.of(scrapeResult));

        assertThat(result.productos()).hasSize(1);
        Product finalProduct = result.productos().get(0);
        assertThat(finalProduct.categoria()).isEqualTo("Buzo");
        assertThat(finalProduct.subCategoria()).isEqualTo("urbano");
        assertThat(finalProduct.marca()).isEqualTo("Adidas");
        assertThat(finalProduct.genero()).isEqualTo("mujer");
    }

    @Test
    @DisplayName("with no locked products, the pipeline is unaffected (backward compatible when productos.cargarClasificacionBloqueada is unstubbed)")
    void withNoLockedProductsPipelineIsUnaffected() {
        String url = "http://test.com/no-lock";
        Product raw = producto(url, "Zapatilla", "running", "Nike", "hombre", "indumentaria");
        ScrapeResult scrapeResult = new ScrapeResult("freres", List.of(raw), null, 10);

        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(mlEnricher.enriquecer(anyList(), any())).thenAnswer(inv -> inv.getArgument(0));

        ResultAggregator.AggregatedResult result = aggregator.agregar(List.of(scrapeResult));

        assertThat(result.productos()).hasSize(1);
        assertThat(result.productos().get(0).categoria()).isEqualTo("Zapatilla");
    }
}

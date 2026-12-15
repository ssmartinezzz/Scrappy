package ar.scraper.db;

import ar.scraper.testsupport.TestRubros;

import ar.scraper.aggregator.NormalizerService;
import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.normalize.CategoryClassifier;
import ar.scraper.aggregator.normalize.GenderResolver;
import ar.scraper.aggregator.normalize.GymratTagger;
import ar.scraper.aggregator.normalize.PackQuantityDetector;
import ar.scraper.aggregator.normalize.SizeNormalizer;
import ar.scraper.aggregator.normalize.SportResolver;
import ar.scraper.aggregator.normalize.SubcategoryResolver;
import ar.scraper.catalog.UpsertStats;
import ar.scraper.classification.BrandExtractor;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.ml.FinanciacionEnricher;
import ar.scraper.ml.MlEnricher;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.SenalEnricher;
import ar.scraper.model.Product;
import ar.scraper.model.SitioCategoriaNodo;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@Epic("Persistence")
@Feature("Site category tree")
@Story("Garment family from the store leaf")
@DisplayName("Leaf path — renormalizing repairs stored Calza shoes from the store tree, and a second run writes nothing")
class PrendaLiderRenormalizarTest extends PostgresTestBase {

    private static final String SITIO = "Nike";
    private static final String URL_ZAPATILLA = "http://nike.test/reax-8-sl";
    private static final String URL_REMERA = "http://nike.test/stride";
    private static final String URL_CAMPERA = "http://nike.test/campera-tejida";
    private static final String CALZA = "Calza";
    private static final String TOTAL = "totalRevisados";
    private static final String CAMBIADA = "categoriaCambiada";

    private static final List<SitioCategoriaNodo> ARBOL = List.of(
            new SitioCategoriaNodo(100, null, "Hombre", false),
            new SitioCategoriaNodo(101, 100, "Calzado", false),
            new SitioCategoriaNodo(200, null, "Ropa", false),
            new SitioCategoriaNodo(201, 200, "remeras-camisetas", false));

    private JdbcTemplate jdbc;
    private ProductRepository productos;
    private SitioCategoriaRepository arbol;
    private NormalizerService normalizador;
    private ResultAggregator agregador;

    @BeforeEach
    void wire() {
        jdbc = new JdbcTemplate(dataSource());
        PlatformTransactionManager tm = TestTransactions.manager(dataSource());
        DataSource conTransaccion = TestTransactions.aware(dataSource());
        SiteRegistry siteRegistry = new SiteRegistry(new JdbcSiteSource(conTransaccion));
        arbol = new SitioCategoriaRepository(conTransaccion);
        productos = new ProductRepository(conTransaccion, siteRegistry, TestRubros.resolver(siteRegistry), tm, arbol);
        normalizador = new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(),
                new BrandExtractor(), new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(),
                TestRubros.resolver(siteRegistry), new GymratTagger(), new SportResolver(), siteRegistry, arbol);
        agregador = new ResultAggregator(normalizador, mock(PythonRunner.class), mock(MlEnricher.class),
                mock(SenalEnricher.class), mock(FinanciacionEnricher.class), mock(MlOutputPort.class),
                mock(CategoriaStatsPort.class), productos);
    }

    private static Product delScrape(String url, String nombre, String hoja, int origenId) {
        return Product.builder()
                .sitio(SITIO).nombre(nombre).precio(150000.0).url(url).imagenUrl("").categoria(hoja)
                .genero("").talles(List.of()).sitioCategoriaOrigenId(origenId).build();
    }

    private String categoriaGuardada(String url) {
        return jdbc.queryForObject("SELECT categoria FROM productos WHERE url = ?", String.class, url);
    }

    private void guardarComoLoDejabaElClasificadorViejo() {
        List<Product> delScrape = List.of(
                delScrape(URL_ZAPATILLA, "Nike Reax 8 SL", "Hombre > Calzado", 101),
                delScrape(URL_REMERA, "Nike Stride", "Ropa > remeras-camisetas", 201),
                delScrape(URL_CAMPERA, "Campera tejida tramada", "Ropa > remeras-camisetas", 201));
        UpsertStats stats = productos.upsertParcial(SITIO, normalizador.normalizar(delScrape), ARBOL);
        assertThat(stats.nuevos()).as("0 is the signature of a swallowed SQL error").isEqualTo(3);
        jdbc.update("UPDATE productos SET categoria = ? WHERE url IN (?, ?)", CALZA, URL_ZAPATILLA, URL_REMERA);
    }

    @Test
    @DisplayName("the tree path of a leaf is the chain of names from the root, read per site")
    void rutaPorOrigenWalksTheTree() {
        guardarComoLoDejabaElClasificadorViejo();

        assertThat(arbol.rutaPorOrigen(SITIO))
                .containsEntry(101, "Hombre > Calzado")
                .containsEntry(201, "Ropa > remeras-camisetas")
                .containsEntry(100, "Hombre");
        assertThat(arbol.rutaPorOrigen("Easy")).doesNotContainKey(101);
        assertThat(arbol.rutaPorOrigen(null)).isEmpty();
    }

    @Test
    @DisplayName("a scrape stores the Nike shoe as Zapatilla, the nameless shirt as Remera, and keeps the knitted jacket a Campera")
    void aFreshScrapeIsRight() {
        List<Product> delScrape = List.of(
                delScrape(URL_ZAPATILLA, "Nike Reax 8 SL", "Hombre > Calzado", 101),
                delScrape(URL_REMERA, "Nike Stride", "Ropa > remeras-camisetas", 201),
                delScrape(URL_CAMPERA, "Campera tejida tramada", "Ropa > remeras-camisetas", 201));

        UpsertStats stats = productos.upsertParcial(SITIO, normalizador.normalizar(delScrape), ARBOL);

        assertThat(stats.nuevos()).as("0 is the signature of a swallowed SQL error").isEqualTo(3);
        assertThat(categoriaGuardada(URL_ZAPATILLA)).isEqualTo("Zapatilla");
        assertThat(categoriaGuardada(URL_REMERA)).isEqualTo("Remera");
        assertThat(categoriaGuardada(URL_CAMPERA)).isEqualTo("Campera");
    }

    @Test
    @DisplayName("renormalizing repairs the stored Calza from the store leaf, and a second run changes and writes nothing")
    void renormalizeRepairsStoredRowsAndIsIdempotent() {
        guardarComoLoDejabaElClasificadorViejo();
        assertThat(categoriaGuardada(URL_ZAPATILLA)).isEqualTo(CALZA);

        Map<String, Integer> primera = agregador.renormalizarCatalogo();
        Map<String, Integer> segunda = agregador.renormalizarCatalogo();

        assertThat(primera.get(TOTAL)).isEqualTo(3);
        assertThat(primera.get(CAMBIADA)).isEqualTo(2);
        assertThat(primera.get("escriturasAplicadas")).isEqualTo(2);
        assertThat(primera.get("escriturasFallidas")).isZero();
        assertThat(categoriaGuardada(URL_ZAPATILLA)).isEqualTo("Zapatilla");
        assertThat(categoriaGuardada(URL_REMERA)).isEqualTo("Remera");
        assertThat(categoriaGuardada(URL_CAMPERA)).isEqualTo("Campera");
        assertThat(segunda.get(TOTAL)).isEqualTo(3);
        assertThat(segunda.get(CAMBIADA)).isZero();
        assertThat(segunda.get("escriturasIntentadas")).as("a second run has nothing to write").isZero();
        assertThat(segunda.get("escriturasAplicadas")).isZero();
    }
}

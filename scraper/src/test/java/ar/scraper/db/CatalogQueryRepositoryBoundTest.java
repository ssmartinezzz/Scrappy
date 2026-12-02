package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogPage;
import ar.scraper.catalog.CatalogResumen;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Scrape run persistence (scrape-run-persistence-and-resume)")
@Story("Readers are isolated from a run in flight")
@DisplayName("CatalogQueryRepository — the reader bound reaches every activo predicate")
class CatalogQueryRepositoryBoundTest extends PostgresTestBase {

    private DatabaseService db;
    private CatalogQueryRepository repo;

    private Instant runStart;

    private static final String VIEJO  = "https://uno.com/viejo";
    private static final String FRESCO = "https://dos.com/fresco";

    @BeforeEach
    void setUp() throws Exception {
        db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        runStart = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        db.upsertProductos(List.of(
                producto("Uno", VIEJO,  "Remera Vieja",  1000.0),
                producto("Dos", FRESCO, "Remera Fresca", 2000.0)));

        fijarTouchedAt(VIEJO, runStart.minusSeconds(10));
        fijarTouchedAt(FRESCO, runStart.plusSeconds(5));

        insertarHija("producto_talle", "talle", VIEJO,  "TALLE-VIEJO");
        insertarHija("producto_talle", "talle", FRESCO, "TALLE-FRESCO");
        insertarHija("producto_badge", "badge", VIEJO,  "BADGE-VIEJO");
        insertarHija("producto_badge", "badge", FRESCO, "BADGE-FRESCO");
    }

    @Test
    @DisplayName("buscar holds back rows the run already re-touched")
    void buscarRespetaLaCota() {
        CatalogPage acotada = repo.buscar(CatalogFilter.todo(), null, 1, 50, Optional.of(runStart));

        assertThat(urls(acotada)).containsExactly(VIEJO);
        assertThat(acotada.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("resumen's aggregate is bounded, so its total agrees with the page")
    void resumenRespetaLaCota() {
        CatalogResumen acotado = repo.resumen(Optional.of(runStart));
        CatalogPage    pagina  = repo.buscar(CatalogFilter.todo(), null, 1, 50, Optional.of(runStart));

        assertThat(acotado.total()).isEqualTo(pagina.total()).isEqualTo(1);
        assertThat(acotado.maxPrecio()).isEqualTo(1000.0);
    }

    @Test
    @DisplayName("the GROUP BY overload is bounded, in facetas and in resumen alike")
    void contarPorExpresionRespetaLaCota() {
        var facetas = repo.facetas(Optional.of(runStart));
        var resumen = repo.resumen(Optional.of(runStart));

        assertThat(facetas.marcas()).containsOnlyKeys("Nike");
        assertThat(facetas.categorias()).containsOnlyKeys("Remera");
        assertThat(resumen.porSitio()).containsOnlyKeys("Uno");
    }

    @Test
    @DisplayName("contarHija is bounded, so talles and badges cannot advertise hidden products")
    void contarHijaRespetaLaCota() {
        var facetas = repo.facetas(Optional.of(runStart));

        assertThat(facetas.talles()).containsKey("TALLE-VIEJO").doesNotContainKey("TALLE-FRESCO");
        assertThat(facetas.badges()).containsKey("BADGE-VIEJO").doesNotContainKey("BADGE-FRESCO");
    }

    @Test
    @DisplayName("the page's total is bounded independently of the page it counts")
    void contarPorWhereRespetaLaCota() {
        CatalogPage acotada = repo.buscar(CatalogFilter.todo(), null, 1, 1, Optional.of(runStart));

        assertThat(acotada.productos()).hasSize(1);
        assertThat(acotada.total())
                .as("the count and the page must come from the same predicate")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("an absent bound serves everything — never 'bound = epoch, serve nothing'")
    void cotaAusenteSirveTodo() {
        CatalogPage    pagina  = repo.buscar(CatalogFilter.todo(), null, 1, 50, Optional.empty());
        CatalogResumen resumen = repo.resumen(Optional.empty());
        var            facetas = repo.facetas(Optional.empty());

        assertThat(urls(pagina)).containsExactlyInAnyOrder(VIEJO, FRESCO);
        assertThat(resumen.total()).isEqualTo(2);
        assertThat(resumen.porSitio()).containsOnlyKeys("Uno", "Dos");
        assertThat(facetas.talles()).containsKeys("TALLE-VIEJO", "TALLE-FRESCO");
        assertThat(facetas.badges()).containsKeys("BADGE-VIEJO", "BADGE-FRESCO");
    }

    @Test
    @DisplayName("a row touched in the run's own first second is held back, not served")
    void filaDelMismoSegundoQuedaOculta() throws Exception {
        fijarTouchedAt(FRESCO, runStart);

        CatalogPage acotada = repo.buscar(CatalogFilter.todo(), null, 1, 50, Optional.of(runStart));

        assertThat(urls(acotada)).containsExactly(VIEJO);
    }

    private List<String> urls(CatalogPage page) {
        return page.productos().stream().map(Product::url).toList();
    }

    private Product producto(String sitio, String url, String nombre, double precio) {
        return Product.builder()
                .sitio(sitio)
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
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

    private void fijarTouchedAt(String url, Instant cuando) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE productos SET touched_at = ? WHERE url = ?")) {
            ps.setObject(1, cuando.truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC));
            ps.setString(2, url);
            assertThat(ps.executeUpdate()).isEqualTo(1);
        }
    }

    private void insertarHija(String tabla, String columna, String url, String valor) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO " + tabla + " (url, posicion, " + columna + ") VALUES (?, 5, ?) "
                             + "ON CONFLICT (url, posicion) DO UPDATE SET " + columna + " = EXCLUDED." + columna)) {
            ps.setString(1, url);
            ps.setString(2, valor);
            ps.executeUpdate();
        }
    }
}

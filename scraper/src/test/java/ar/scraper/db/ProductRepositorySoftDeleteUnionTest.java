package ar.scraper.db;

import ar.scraper.catalog.UpsertStats;
import ar.scraper.scrape.CorridaEnCurso;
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
import java.sql.ResultSet;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Scrape run persistence (scrape-run-persistence-and-resume)")
@Story("Soft-delete scope spans the whole run, not just the last batch")
@DisplayName("ProductRepository — soft-delete union derived from touched_at")
class ProductRepositorySoftDeleteUnionTest extends PostgresTestBase {

    private DatabaseService db;

    private Instant runStart;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        runStart = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }

    private CorridaEnCurso corridaSobre(String... sitios) throws Exception {
        long runId = db.crearScrapeRun(UUID.randomUUID(), runStart, null, null, List.of(sitios));
        return new CorridaEnCurso(runId, runStart);
    }

    @Test
    @DisplayName("A non-resumed run sweeps exactly what the batch-derived scope swept")
    void unionEquivaleAlAlcanceDerivadoDelBatch() throws Exception {
        db.upsertProductos(List.of(
                productoDe("Uno", "https://uno.com/a", "A", 1000.0),
                productoDe("Uno", "https://uno.com/b", "B", 2000.0)));
        fijarTouchedAt("https://uno.com/a", runStart.minusSeconds(10));
        fijarTouchedAt("https://uno.com/b", runStart.minusSeconds(10));

        UpsertStats stats = db.upsertProductos(
                List.of(productoDe("Uno", "https://uno.com/a", "A", 1000.0)),
                corridaSobre("Uno"));

        assertThat(stats.desactivados()).isEqualTo(1);
        assertThat(estaActivo("https://uno.com/a")).isTrue();
        assertThat(estaActivo("https://uno.com/b")).isFalse();
    }

    @Test
    @DisplayName("A resumed run sweeps sites the crashed half covered, not just the resumed half")
    void unionAbarcaElSegmentoAnterior() throws Exception {
        db.upsertProductos(List.of(productoDe("Uno", "https://uno.com/viejo", "Viejo", 500.0)));
        fijarTouchedAt("https://uno.com/viejo", runStart.minusSeconds(10));

        db.upsertParcial(List.of(productoDe("Uno", "https://uno.com/nuevo", "Nuevo", 700.0)));
        fijarTouchedAt("https://uno.com/nuevo", runStart.plusSeconds(1));

        UpsertStats stats = db.upsertProductos(
                List.of(productoDe("Dos", "https://dos.com/x", "X", 900.0)),
                corridaSobre("Uno", "Dos"));

        assertThat(estaActivo("https://uno.com/viejo")).isFalse();
        assertThat(estaActivo("https://uno.com/nuevo")).isTrue();
        assertThat(estaActivo("https://dos.com/x")).isTrue();
        assertThat(stats.desactivados()).isEqualTo(1);
    }

    @Test
    @DisplayName("A row touched in the run's own first second is inside the union")
    void filaDelMismoSegundoQuedaDentroDeLaUnion() throws Exception {
        db.upsertProductos(List.of(
                productoDe("Uno", "https://uno.com/borde", "Borde", 100.0),
                productoDe("Uno", "https://uno.com/otro", "Otro", 200.0)));
        fijarTouchedAt("https://uno.com/borde", runStart);
        fijarTouchedAt("https://uno.com/otro", runStart.minusSeconds(10));

        UpsertStats stats = db.upsertProductos(
                List.of(productoDe("Uno", "https://uno.com/otro", "Otro", 200.0)),
                corridaSobre("Uno"));

        assertThat(estaActivo("https://uno.com/borde")).isTrue();
        assertThat(estaActivo("https://uno.com/otro")).isTrue();
        assertThat(stats.desactivados()).isZero();
    }

    @Test
    @DisplayName("A site this run never enrolled stays out of the sweep, however fresh the window is")
    void laVentanaNoArrastraSitiosDeOtraCorrida() throws Exception {
        db.upsertProductos(List.of(
                productoDe("Uno", "https://uno.com/a", "A", 1000.0),
                productoDe("Dos", "https://dos.com/viejo", "Viejo", 500.0),
                productoDe("Dos", "https://dos.com/fresco", "Fresco", 600.0)));
        fijarTouchedAt("https://uno.com/a", runStart.minusSeconds(10));
        fijarTouchedAt("https://dos.com/viejo", runStart.minusSeconds(10));
        fijarTouchedAt("https://dos.com/fresco", runStart.plusSeconds(5));

        UpsertStats stats = db.upsertProductos(
                List.of(productoDe("Uno", "https://uno.com/a", "A", 1000.0)),
                corridaSobre("Uno"));

        assertThat(estaActivo("https://dos.com/viejo"))
                .as("nobody looked at site Dos in this run, so nothing about it is absent")
                .isTrue();
        assertThat(estaActivo("https://dos.com/fresco")).isTrue();
        assertThat(estaActivo("https://uno.com/a")).isTrue();
        assertThat(stats.desactivados()).isZero();
    }

    @Test
    @DisplayName("Enrolling a site is not enough: it must also have been written in the window")
    void unSitioEnroladoSinFilasNoEntraAlAlcance() throws Exception {
        db.upsertProductos(List.of(
                productoDe("Uno", "https://uno.com/a", "A", 1000.0),
                productoDe("Dos", "https://dos.com/intacto", "Intacto", 500.0)));
        fijarTouchedAt("https://uno.com/a", runStart.minusSeconds(10));
        fijarTouchedAt("https://dos.com/intacto", runStart.minusSeconds(10));

        UpsertStats stats = db.upsertProductos(
                List.of(productoDe("Uno", "https://uno.com/a", "A", 1000.0)),
                corridaSobre("Uno", "Dos"));

        assertThat(estaActivo("https://dos.com/intacto"))
                .as("a broken scraper is not a vanished catalogue — SiteYieldGuard's job, not the sweep's")
                .isTrue();
        assertThat(stats.desactivados()).isZero();
    }

    private Product productoDe(String sitio, String url, String nombre, double precio) {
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
            assertThat(ps.executeUpdate())
                    .as("fixture row %s must exist before its touched_at is pinned", url)
                    .isEqualTo(1);
        }
    }

    private boolean estaActivo(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT activo FROM productos WHERE url = ?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).as("row %s must exist", url).isTrue();
                return rs.getBoolean(1);
            }
        }
    }
}

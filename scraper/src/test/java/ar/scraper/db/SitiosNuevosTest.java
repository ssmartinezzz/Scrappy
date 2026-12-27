package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ScrapeRunRepository — sites added after the first completed run and never scraped")
class SitiosNuevosTest extends PostgresTestBase {

    private static final Instant PRIMERA = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant DESPUES = Instant.parse("2026-06-01T10:00:00Z");
    private static final String NUEVO = "v183nuevo";

    @BeforeEach
    void sitiosDeSiempre() throws Exception {
        ejecutar("UPDATE sitio SET creado_en = '2025-12-01T00:00:00Z'");
        ejecutar("INSERT INTO sitio (nombre, sitio_key, plataforma, origen, creado_en) VALUES "
                + "('V183 Nuevo', '" + NUEVO + "', 'tiendanube', 'config', '2026-05-01T00:00:00Z')");
    }

    @AfterEach
    void borrarSitio() throws Exception {
        if (dataSource() == null) return;
        ejecutar("DELETE FROM productos WHERE sitio_key = '" + NUEVO + "'");
        ejecutar("DELETE FROM scrape_run_site WHERE sitio_key = '" + NUEVO + "'");
        ejecutar("DELETE FROM sitio WHERE sitio_key = '" + NUEVO + "'");
    }

    @Test
    @DisplayName("a fresh install has no new sites, not even while its first run is open")
    void freshInstallHasNone() {
        assertThat(repo().sitiosNuevos()).isEmpty();

        repo().crear(UUID.randomUUID(), PRIMERA, null, null, List.of("freres"));

        assertThat(repo().sitiosNuevos()).isEmpty();
    }

    @Test
    @DisplayName("a first run over one site does not turn the skipped old ones into new")
    void unchosenOldSitesAreNotNew() {
        corrida(PRIMERA, "freres", "DONE");

        assertThat(repo().sitiosNuevos()).containsExactly(NUEVO);
    }

    @Test
    @DisplayName("a failed scrape keeps the site new and a finished one clears it, even with zero products")
    void onlyAFinishedScrapeClearsIt() {
        corrida(PRIMERA, "freres", "DONE");

        corrida(DESPUES, NUEVO, "ERROR");
        assertThat(repo().sitiosNuevos()).containsExactly(NUEVO);

        corrida(DESPUES.plusSeconds(3600), NUEVO, "DONE");
        assertThat(repo().sitiosNuevos()).isEmpty();
    }

    @Test
    @DisplayName("a site with products in the catalog is not new even without run history")
    void productsClearIt() throws Exception {
        corrida(PRIMERA, "freres", "DONE");
        ejecutar("INSERT INTO productos (url, sitio, nombre, precio) VALUES "
                + "('https://v183.test/p', 'V183 Nuevo', 'Remera', 1000)");

        assertThat(repo().sitiosNuevos()).isEmpty();
    }

    private void corrida(Instant inicio, String sitio, String estado) {
        long runId = repo().crear(UUID.randomUUID(), inicio, null, null, List.of(sitio));
        repo().marcarSitioTerminado(runId, sitio, estado, 0, null, inicio.plusSeconds(60));
        repo().finalizar(runId, "COMPLETED", 0, inicio.plusSeconds(120));
    }

    private ScrapeRunRepository repo() {
        return TestTransactions.proxy(new ScrapeRunRepository(TestTransactions.aware(dataSource())),
                TestTransactions.manager(dataSource()));
    }

    private void ejecutar(String sql) throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate(sql);
        }
    }
}

package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V179 / V180 — flint platform value, Flint and ENA seeds, contained rollbacks")
class V179V180FlintEnaTest extends PostgresTestBase {

    private static final String CHECK_CON_FLINT =
            "conname = 'sitio_plataforma_check' AND pg_get_constraintdef(oid) LIKE '%flint%'";

    @ParameterizedTest(name = "{0} runs on {2}")
    @CsvSource({"flint, Flint, flint", "ena, ENA, shopify"})
    void seedsAnOwnBrandSupplementStore(String key, String nombre, String plataforma) throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(count(st, "sitio", "sitio_key = '" + key + "' AND nombre = '" + nombre + "' AND plataforma = '" + plataforma
                    + "' AND monomarca AND origen = 'config' AND rubro_forzado IS NULL AND rubro_por_defecto = 'suplementos'")).isEqualTo(1);
            assertThat(count(st, "marca", "nombre = '" + nombre + "'")).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("the rollback removes both sites and the Flint brand, and keeps ENA, which V21 seeded")
    void rollbackIsContained() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                int antes = count(st, "sitio", "true");

                st.execute(DocumentedRollback.sqlFor("V180"));
                st.execute(DocumentedRollback.sqlFor("V179"));

                assertThat(count(st, "sitio", "sitio_key IN ('flint', 'ena')")).isZero();
                assertThat(count(st, "sitio", "true")).isEqualTo(antes - 2);
                assertThat(count(st, "marca", "nombre = 'Flint'")).isZero();
                assertThat(count(st, "marca", "nombre = 'ENA'")).isEqualTo(1);
                assertThat(count(st, "pg_constraint", CHECK_CON_FLINT)).isZero();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("a site with a recorded run survives the rollback, with its brand")
    void rollbackKeepsAReferencedSite() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("""
                        INSERT INTO scrape_run (scrape_uuid, started_at, finished_at, status)
                        VALUES ('17917917-9179-4179-8179-179179179179', now(), now(), 'COMPLETED')
                        """);
                st.execute("""
                        INSERT INTO scrape_run_site (scrape_run_id, sitio_key, status)
                        SELECT id, 'flint', 'DONE' FROM scrape_run
                        WHERE scrape_uuid = '17917917-9179-4179-8179-179179179179'
                        """);

                st.execute(DocumentedRollback.sqlFor("V180"));
                st.execute(DocumentedRollback.sqlFor("V179"));

                assertThat(count(st, "sitio", "sitio_key = 'flint'")).isEqualTo(1);
                assertThat(count(st, "marca", "nombre = 'Flint'")).isEqualTo(1);
                assertThat(count(st, "sitio", "sitio_key = 'ena'")).isZero();
                assertThat(count(st, "pg_constraint", CHECK_CON_FLINT)).isEqualTo(1);
            } finally {
                c.rollback();
            }
        }
    }

    private static int count(Statement st, String tabla, String condicion) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT count(*) FROM " + tabla + " WHERE " + condicion)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}

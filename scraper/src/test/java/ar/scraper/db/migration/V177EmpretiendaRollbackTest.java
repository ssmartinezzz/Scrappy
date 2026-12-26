package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V177 — Empretienda platform and Tazas Rayuela seed")
class V177EmpretiendaRollbackTest extends PostgresTestBase {

    private static final String MIGRACION = "/db/migration/V177__platform_vocabulary_empretienda_tazasrayuela.sql";
    private static final String HOJAS = "sitio_key = 'tazasrayuela'";

    @Test
    @DisplayName("a recorded run keeps the seed and platform consistent without products")
    void rollbackPreservesSiteReferencedByRun() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("""
                        INSERT INTO scrape_run (scrape_uuid, started_at, finished_at, status)
                        VALUES ('17717717-7177-4177-8177-177177177177', now(), now(), 'COMPLETED')
                        """);
                st.execute("""
                        INSERT INTO scrape_run_site (scrape_run_id, sitio_key, status)
                        SELECT id, 'tazasrayuela', 'DONE' FROM scrape_run
                        WHERE scrape_uuid = '17717717-7177-4177-8177-177177177177'
                        """);

                st.execute(DocumentedRollback.sqlFor("V177"));

                assertSeedAndPlatformPreserved(st);
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("a financing promo keeps the seed and platform consistent without products")
    void rollbackPreservesSiteReferencedByPromo() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("""
                        INSERT INTO promo_financiacion (sitio_key, medio_pago_id, tipo, pct, alcance)
                        SELECT 'tazasrayuela', id, 'descuento', 10, 'sitio'
                        FROM medio_pago ORDER BY id LIMIT 1
                        """);

                st.execute(DocumentedRollback.sqlFor("V177"));

                assertSeedAndPlatformPreserved(st);
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("every mapped leaf has a category and a sub that exist")
    void seedsTheLeaves() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlFor("V180"));
                st.execute(DocumentedRollback.sqlFor("V179"));
                st.execute(migracion());

                assertThat(count(st, "sitio_categoria", HOJAS)).isEqualTo(16);
                assertThat(count(st, "sitio_categoria", HOJAS + " AND (categoria IS NULL OR sub_categoria IS NULL)")).isZero();
                assertThat(count(st, "sitio_categoria", HOJAS + " AND categoria NOT IN (SELECT nombre FROM categoria)")).isZero();
                assertThat(count(st, "sitio_categoria", HOJAS
                        + " AND origen_id = 3997007 AND categoria = 'Bazar' AND sub_categoria = 'Mate y Accesorios'")).isEqualTo(1);
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("without references the rollback removes the site, its brand, its leaves and the platform")
    void rollbackRemovesEverythingWithoutReferences() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlFor("V180"));
                st.execute(DocumentedRollback.sqlFor("V179"));
                st.execute(migracion());
                long ajenas = count(st, "sitio_categoria", "NOT (" + HOJAS + ")");

                st.execute(DocumentedRollback.sqlFor("V177"));

                assertThat(count(st, "sitio", HOJAS)).isZero();
                assertThat(count(st, "marca", "nombre = 'Tazas Rayuela'")).isZero();
                assertThat(count(st, "sitio_categoria", HOJAS)).isZero();
                assertThat(count(st, "sitio_categoria", "true")).isEqualTo(ajenas);
                assertThat(count(st, "pg_constraint", "conname = 'sitio_plataforma_check' "
                        + "AND pg_get_constraintdef(oid) LIKE '%empretienda%'")).isZero();
            } finally {
                c.rollback();
            }
        }
    }

    private static String migracion() throws IOException {
        try (InputStream in = Objects.requireNonNull(V177EmpretiendaRollbackTest.class.getResourceAsStream(MIGRACION))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void assertSeedAndPlatformPreserved(Statement st) throws Exception {
        assertThat(count(st, "sitio", "sitio_key = 'tazasrayuela'")).isEqualTo(1);
        assertThat(count(st, "marca", "nombre = 'Tazas Rayuela'")).isEqualTo(1);
        try (ResultSet rs = st.executeQuery(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                        + "WHERE conrelid = 'sitio'::regclass AND conname = 'sitio_plataforma_check'")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).contains("empretienda");
        }
    }

    private static long count(Statement st, String tabla, String condicion) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT COUNT(*) FROM " + tabla + " WHERE " + condicion)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}

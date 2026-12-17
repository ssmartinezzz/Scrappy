package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V177 — Empretienda platform and Tazas Rayuela seed")
class V177EmpretiendaRollbackTest extends PostgresTestBase {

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

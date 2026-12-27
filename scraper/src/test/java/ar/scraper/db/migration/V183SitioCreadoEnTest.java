package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V183 — sitio.creado_en, its backfill and its rollback")
class V183SitioCreadoEnTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back drops the column; reapplying dates each site by its first run, or now if it never ran")
    void rollbackAndBackfill() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO scrape_run (scrape_uuid, started_at, finished_at, status) VALUES "
                        + "(gen_random_uuid(), '2026-02-01T00:00:00Z', '2026-02-01T01:00:00Z', 'COMPLETED'), "
                        + "(gen_random_uuid(), '2026-03-01T00:00:00Z', '2026-03-01T01:00:00Z', 'COMPLETED')");
                st.executeUpdate("INSERT INTO scrape_run_site (scrape_run_id, sitio_key, status) "
                        + "SELECT id, 'freres', 'DONE' FROM scrape_run");

                st.execute(DocumentedRollback.sqlFor("V183"));
                assertThat(uno(st, "SELECT count(*) FROM information_schema.columns "
                        + "WHERE table_name = 'sitio' AND column_name = 'creado_en'")).isEqualTo("0");

                st.execute(migracion());
                assertThat(uno(st, "SELECT creado_en = '2026-02-01T00:00:00Z' FROM sitio WHERE sitio_key = 'freres'")).isEqualTo("t");
                assertThat(uno(st, "SELECT creado_en = now() FROM sitio WHERE sitio_key = 'blinktrash'")).isEqualTo("t");
            } finally {
                c.rollback();
            }
        }
    }

    private static String migracion() throws Exception {
        try (var in = V183SitioCreadoEnTest.class.getResourceAsStream("/db/migration/V183__sitio_creado_en.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String uno(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }
}

package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V174 migration — the group price stats are gone and the documented rollback brings them back")
class V174RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("after the migration neither the group table nor ml_grupo exist, and the segment ones do")
    void theMigrationRetiresTheGroup() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(existeTabla(st, "grupo_precio_stats")).isFalse();
            assertThat(existeColumna(st, "productos", "ml_grupo")).isFalse();
            assertThat(existeTabla(st, "segmento_precio_stats")).isTrue();
            assertThat(existeColumna(st, "productos", "ml_segmento_id")).isTrue();
        }
    }

    @Test
    @DisplayName("the rollback recreates the V170 table and column with their shape")
    void rollbackRestoresTheGroupObjects() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlFor("V174"));

                assertThat(existeTabla(st, "grupo_precio_stats")).isTrue();
                assertThat(existeColumna(st, "productos", "ml_grupo")).isTrue();
                for (String columna : new String[] {"grupo", "etiqueta", "n", "mean", "median", "mode", "std", "cv",
                        "q1", "q3", "iqr", "mad", "fence_low", "fence_high", "updated_at"}) {
                    assertThat(existeColumna(st, "grupo_precio_stats", columna)).as(columna).isTrue();
                }
                assertThat(valor(st, "SELECT count(*) FROM grupo_precio_stats")).isEqualTo("0");
                assertThat(existeTabla(st, "segmento_precio_stats")).as("V173 stays").isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the restored column takes a value, so the old sp_upsert_run still has somewhere to write")
    void restoredColumnIsWritable() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlFor("V174"));
                st.execute("INSERT INTO grupo_precio_stats (grupo, etiqueta) VALUES ('remera|Hombre', 'Remera · Hombre')");

                assertThat(valor(st, "SELECT etiqueta FROM grupo_precio_stats WHERE grupo = 'remera|Hombre'"))
                        .isEqualTo("Remera · Hombre");
                assertThat(valor(st, "SELECT count(*) FROM productos WHERE ml_grupo IS NOT NULL")).isEqualTo("0");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("V173 and V170 roll back after V174 has put their objects back, so the chain still runs top to bottom")
    void olderRollbacksStillRunAfterV174() throws Exception {
        for (String version : new String[] {"V173", "V170"}) {
            try (Connection c = dataSource().getConnection()) {
                c.setAutoCommit(false);
                try (Statement st = c.createStatement()) {
                    st.execute(DocumentedRollback.sqlWithNewer(version));

                    assertThat(existeTabla(st, "grupo_precio_stats")).as(version).isEqualTo(!"V170".equals(version));
                    assertThat(existeColumna(st, "productos", "ml_segmento_id")).as(version).isFalse();
                    assertThat(existeTabla(st, "segmento_precio_stats")).as(version).isFalse();
                } finally {
                    c.rollback();
                }
            }
        }
    }

    private static String valor(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as(sql).isTrue();
            return rs.getString(1);
        }
    }

    private static boolean existeTabla(Statement st, String tabla) throws Exception {
        return Integer.parseInt(valor(st, """
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name = '%s'
                """.formatted(tabla))) > 0;
    }

    private static boolean existeColumna(Statement st, String tabla, String columna) throws Exception {
        return Integer.parseInt(valor(st, """
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = '%s' AND column_name = '%s'
                """.formatted(tabla, columna))) > 0;
    }
}

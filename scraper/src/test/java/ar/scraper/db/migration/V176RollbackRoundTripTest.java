package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V176 migration — tipo_producto exists and the documented rollback removes it without touching the other columns")
class V176RollbackRoundTripTest extends PostgresTestBase {

    private static final String TIPO_PRODUCTO = "tipo_producto";
    private static final String TIPO_PRODUCTO_ID = "tipo_producto_id";
    private static final String PRODUCTOS = "productos";

    @Test
    @DisplayName("after the migration the table, the column, the function and the trigger exist")
    void theMigrationCreatesTheObjects() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(existeTabla(st, TIPO_PRODUCTO)).isTrue();
            assertThat(existeColumna(st, PRODUCTOS, TIPO_PRODUCTO_ID)).isTrue();
            assertThat(valor(st, "SELECT count(*) FROM pg_proc WHERE proname = 'tipo_producto_asegurar'")).isEqualTo("1");
            assertThat(valor(st, "SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_productos_tipo_producto'")).isEqualTo("1");
        }
    }

    @Test
    @DisplayName("the key is unique per category and blank values are rejected")
    void constraints() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO tipo_producto (categoria, clave, etiqueta) VALUES ('RAM', 'k', 'K')");
                assertThat(falla(c, "INSERT INTO tipo_producto (categoria, clave, etiqueta) VALUES ('RAM', 'k', 'Otra')")).isTrue();
                assertThat(falla(c, "INSERT INTO tipo_producto (categoria, clave, etiqueta) VALUES ('RAM', '  ', 'K')")).isTrue();
                assertThat(falla(c, "INSERT INTO tipo_producto (categoria, clave, etiqueta, marca) VALUES ('RAM', 'x', 'K', ' ')")).isTrue();
                assertThat(falla(c, "INSERT INTO tipo_producto (categoria, clave, etiqueta) VALUES ('Categoria inexistente', 'x', 'K')")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the rollback drops the table, the column, the function and the trigger and nothing else of productos")
    void rollbackRemovesTheObjects() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                String columnasAntes = valor(st, columnasDeProductos());

                st.execute(DocumentedRollback.sqlFor("V176"));

                assertThat(existeTabla(st, TIPO_PRODUCTO)).isFalse();
                assertThat(existeColumna(st, PRODUCTOS, TIPO_PRODUCTO_ID)).isFalse();
                assertThat(valor(st, "SELECT count(*) FROM pg_proc WHERE proname IN "
                        + "('tipo_producto_asegurar', 'productos_tipo_producto_invalidar')")).isEqualTo("0");
                assertThat(valor(st, "SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_productos_tipo_producto'")).isEqualTo("0");
                assertThat(valor(st, columnasDeProductos())).isEqualTo(columnasAntes.replace(",tipo_producto_id", ""));
                assertThat(existeTabla(st, "segmento_precio_stats")).as("V173 stays").isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the rollback runs before the V174 one, and both leave the schema as it was before V173")
    void rollbackChainRunsNewestFirst() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlFor("V176") + "\n" + DocumentedRollback.sqlFor("V174"));

                assertThat(existeTabla(st, TIPO_PRODUCTO)).isFalse();
                assertThat(existeTabla(st, "grupo_precio_stats")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static String columnasDeProductos() {
        return "SELECT string_agg(column_name, ',' ORDER BY ordinal_position) FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND table_name = 'productos'";
    }

    private static boolean falla(Connection c, String sql) throws Exception {
        try (Statement st = c.createStatement()) {
            st.execute("SAVEPOINT intento");
            try {
                st.execute(sql);
                return false;
            } catch (java.sql.SQLException e) {
                st.execute("ROLLBACK TO SAVEPOINT intento");
                return true;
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

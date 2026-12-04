package ar.scraper.db.migration;

import ar.scraper.atributos.ModeloDeCalzado;
import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("V156 migration — the model lookup mirrors its Java owner and the attribute table keeps no derived use")
class V156CalzadoSchemaTest extends PostgresTestBase {

    private static final String URL = "https://v156.test/p";

    private List<String> sembrados(String tabla) throws SQLException {
        List<String> nombres = new ArrayList<>();
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT nombre FROM " + tabla)) {
            while (rs.next()) nombres.add(rs.getString(1));
        }
        return nombres;
    }

    @Test
    @DisplayName("modelo_calzado is exactly the canonical model vocabulary the extractor can emit")
    void modeloIgualAlVocabulario() throws Exception {
        assertThat(sembrados("modelo_calzado"))
                .containsExactlyInAnyOrderElementsOf(ModeloDeCalzado.vocabularioCompleto());
    }

    @Test
    @DisplayName("the attribute table has no use column and its row cascades with its product")
    void sinUsoYConCascada() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                try (ResultSet rs = st.executeQuery("SELECT column_name FROM information_schema.columns "
                        + "WHERE table_name = 'producto_attr_calzado' ORDER BY column_name")) {
                    List<String> columnas = new ArrayList<>();
                    while (rs.next()) columnas.add(rs.getString(1));
                    assertThat(columnas).containsExactly("actualizado_at", "modelo_id", "url");
                }
                st.execute("INSERT INTO producto_attr_calzado (url, modelo_id) SELECT '" + URL
                        + "', id FROM modelo_calzado WHERE nombre = 'Ultraboost'");
                st.execute("DELETE FROM productos WHERE url = '" + URL + "'");
                try (ResultSet rs = st.executeQuery("SELECT count(*) FROM producto_attr_calzado")) {
                    rs.next();
                    assertThat(rs.getInt(1)).isZero();
                }
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented rollback removes both tables and keeps V155 intact")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_calzado (url, modelo_id) SELECT '" + URL
                        + "', id FROM modelo_calzado WHERE nombre = 'Old Skool'");

                st.execute(DocumentedRollback.sqlFor("V156"));

                for (String tabla : List.of("producto_attr_calzado", "modelo_calzado")) {
                    assertThat(existeTabla(st, tabla)).as(tabla).isFalse();
                }
                assertThat(existeTabla(st, "producto_attr_perfume")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static void sembrar(Statement st) throws SQLException {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES ('" + URL + "', 'Sitio', 'Producto', 1000, 'indumentaria', 'Zapatilla Running')");
        st.execute("SAVEPOINT s0");
    }

    private static boolean existeTabla(Statement st, String tabla) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = '" + tabla + "'")) {
            rs.next();
            return rs.getInt(1) > 0;
        }
    }
}

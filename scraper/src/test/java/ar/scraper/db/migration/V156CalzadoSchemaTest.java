package ar.scraper.db.migration;

import ar.scraper.atributos.ModeloDeCalzado;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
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

@DisplayName("V156 migration — the footwear lookups mirror their Java owners and the attribute table guards its shape")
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
    @DisplayName("uso_calzado is exactly the known UsoDeCalzado labels")
    void usoIgualAlEnum() throws Exception {
        List<String> esperadas = new ArrayList<>();
        for (UsoDeCalzado u : UsoDeCalzado.values()) if (u.conocido()) esperadas.add(u.etiqueta());
        assertThat(sembrados("uso_calzado")).containsExactlyInAnyOrderElementsOf(esperadas);
    }

    @Test
    @DisplayName("modelo_calzado is exactly the GarmentTaxonomy model vocabulary the extractor can emit")
    void modeloIgualAlVocabulario() throws Exception {
        assertThat(sembrados("modelo_calzado"))
                .containsExactlyInAnyOrderElementsOf(ModeloDeCalzado.vocabularioCompleto());
    }

    @Test
    @DisplayName("an unknown use is rejected and the attribute row cascades with its product")
    void restricciones() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                assertThatThrownBy(() -> st.execute("INSERT INTO uso_calzado (nombre) VALUES ('Inventado')"))
                        .isInstanceOf(SQLException.class).hasMessageContaining("chk_uso_calzado_nombre_domain");
                st.execute("ROLLBACK TO SAVEPOINT s0");
                st.execute("INSERT INTO producto_attr_calzado (url, uso_id, modelo_id) SELECT '" + URL
                        + "', (SELECT id FROM uso_calzado WHERE nombre = 'Running'), "
                        + "(SELECT id FROM modelo_calzado WHERE nombre = 'ultraboost')");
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
    @DisplayName("the documented rollback removes the three tables and keeps V155 intact")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_calzado (url, uso_id) SELECT '" + URL
                        + "', id FROM uso_calzado WHERE nombre = 'Skate'");

                st.execute(DocumentedRollback.sqlFor("V156"));

                for (String tabla : List.of("producto_attr_calzado", "uso_calzado", "modelo_calzado")) {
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

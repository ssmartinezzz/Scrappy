package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.atributos.belleza.Concentracion;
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

@DisplayName("V155 migration — concentracion_perfume mirrors the Java enum and the attribute tables guard their shape")
class V155BellezaSchemaTest extends PostgresTestBase {

    private static final String URL = "https://v155.test/p";

    @Test
    @DisplayName("the seeded lookup is exactly the known Concentracion labels")
    void lookupIgualAlEnum() throws Exception {
        List<String> sembrados = new ArrayList<>();
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT nombre FROM concentracion_perfume")) {
            while (rs.next()) sembrados.add(rs.getString(1));
        }
        List<String> esperadas = new ArrayList<>();
        for (Concentracion c : Concentracion.values()) if (c.conocida()) esperadas.add(c.etiqueta());
        assertThat(sembrados).containsExactlyInAnyOrderElementsOf(esperadas);
    }

    @Test
    @DisplayName("an unknown concentration and a non-positive volume are rejected")
    void restricciones() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                assertThatThrownBy(() -> st.execute("INSERT INTO concentracion_perfume (nombre) VALUES ('Inventada')"))
                        .isInstanceOf(SQLException.class).hasMessageContaining("chk_concentracion_perfume_nombre_domain");
                st.execute("ROLLBACK TO SAVEPOINT s0");
                assertThatThrownBy(() -> st.execute(
                        "INSERT INTO producto_attr_perfume (url, volumen_ml) VALUES ('" + URL + "', 0)"))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("chk_producto_attr_perfume_volumen_positivo");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented rollback removes the three tables and keeps V154 intact")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_perfume (url, volumen_ml, concentracion_id) "
                        + "SELECT '" + URL + "', 100, id FROM concentracion_perfume WHERE nombre = 'Colonia'");

                st.execute(DocumentedRollback.sqlFor("V155"));

                for (String tabla : List.of("producto_attr_perfume", "producto_attr_desodorante", "concentracion_perfume")) {
                    assertThat(existeTabla(st, tabla)).as(tabla).isFalse();
                }
                assertThat(existeTabla(st, "producto_attr_suplemento")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static void sembrar(Statement st) throws SQLException {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES ('" + URL + "', 'Sitio', 'Producto', 1000, 'belleza', 'Perfume')");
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

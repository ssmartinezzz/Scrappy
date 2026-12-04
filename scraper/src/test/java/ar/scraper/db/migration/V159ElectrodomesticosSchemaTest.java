package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("V159 migration — the five attribute tables reject non-positive measures and the rollback removes them")
class V159ElectrodomesticosSchemaTest extends PostgresTestBase {

    private static final String URL = "https://v159.test/p";

    private static final List<String> TABLAS = List.of("producto_attr_celular", "producto_attr_televisor",
            "producto_attr_heladera", "producto_attr_lavarropas", "producto_attr_electro");

    @Test
    @DisplayName("a zero or negative measure is rejected by name in every table")
    void restricciones() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                rechaza(st, "INSERT INTO producto_attr_celular (url, almacenamiento_gb) VALUES ('" + URL + "', 0)",
                        "chk_producto_attr_celular_almacenamiento_positivo");
                rechaza(st, "INSERT INTO producto_attr_televisor (url, pulgadas) VALUES ('" + URL + "', 0)",
                        "chk_producto_attr_televisor_pulgadas_positivas");
                rechaza(st, "INSERT INTO producto_attr_heladera (url, litros) VALUES ('" + URL + "', 0)",
                        "chk_producto_attr_heladera_litros_positivos");
                rechaza(st, "INSERT INTO producto_attr_lavarropas (url, carga_kg) VALUES ('" + URL + "', 0)",
                        "chk_producto_attr_lavarropas_carga_positiva");
                rechaza(st, "INSERT INTO producto_attr_electro (url, litros) VALUES ('" + URL + "', 0)",
                        "chk_producto_attr_electro_litros_positivos");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("a row of NULL measures is accepted and deleting the product cascades")
    void nulosYCascada() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                for (String tabla : TABLAS) st.execute("INSERT INTO " + tabla + " (url) VALUES ('" + URL + "')");
                st.execute("DELETE FROM productos WHERE url = '" + URL + "'");
                for (String tabla : TABLAS) {
                    try (ResultSet rs = st.executeQuery("SELECT count(*) FROM " + tabla)) {
                        rs.next();
                        assertThat(rs.getInt(1)).as(tabla).isZero();
                    }
                }
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented rollback removes the five tables and keeps V158 intact")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_heladera (url, litros) VALUES ('" + URL + "', 300)");

                st.execute(DocumentedRollback.sqlFor("V159"));

                for (String tabla : TABLAS) assertThat(existeTabla(st, tabla)).as(tabla).isFalse();
                assertThat(existeTabla(st, "producto_attr_juguete")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static void rechaza(Statement st, String sql, String restriccion) throws SQLException {
        assertThatThrownBy(() -> st.execute(sql)).isInstanceOf(SQLException.class).hasMessageContaining(restriccion);
        st.execute("ROLLBACK TO SAVEPOINT s0");
    }

    private static void sembrar(Statement st) throws SQLException {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES ('" + URL + "', 'Sitio', 'Producto', 1000, 'tecnologia', 'Celular')");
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

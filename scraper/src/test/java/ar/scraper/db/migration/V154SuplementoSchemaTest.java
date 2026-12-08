package ar.scraper.db.migration;

import ar.scraper.atributos.TaxonomiaDeSuplementos;
import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("V154 migration — suplemento_subtipo mirrors the Java taxonomy and producto_attr_suplemento guards its shape")
class V154SuplementoSchemaTest extends PostgresTestBase {

    private static final String URL = "https://v154.test/p";

    @Test
    @DisplayName("the seeded lookup is exactly the subtipos TaxonomiaDeSuplementos declares")
    void lookupIgualALaTaxonomia() throws Exception {
        Set<String> sembrados = new LinkedHashSet<>();
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT nombre FROM suplemento_subtipo ORDER BY id")) {
            while (rs.next()) sembrados.add(rs.getString(1));
        }
        assertThat(sembrados).containsExactlyInAnyOrderElementsOf(TaxonomiaDeSuplementos.subtipos()).hasSize(33);
    }

    @Test
    @DisplayName("a subtipo outside the vocabulary is rejected")
    void subtipoFueraDelDominio() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute("INSERT INTO suplemento_subtipo (nombre) VALUES ('Inventado')"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("chk_suplemento_subtipo_nombre_domain");
        }
    }

    @Test
    @DisplayName("family and value are both present or both NULL, the value is positive, the family is closed")
    void restricciones() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                assertRechaza(st, "chk_producto_attr_suplemento_tamanio_par",
                        "INSERT INTO producto_attr_suplemento (url, tamanio_familia) VALUES ('" + URL + "', 'MASA')");
                assertRechaza(st, "chk_producto_attr_suplemento_valor_positivo",
                        "INSERT INTO producto_attr_suplemento (url, tamanio_familia, tamanio_valor) "
                                + "VALUES ('" + URL + "', 'MASA', 0)");
                assertRechaza(st, "chk_producto_attr_suplemento_familia",
                        "INSERT INTO producto_attr_suplemento (url, tamanio_familia, tamanio_valor) "
                                + "VALUES ('" + URL + "', 'PESO', 5)");
                st.execute("INSERT INTO producto_attr_suplemento (url) VALUES ('" + URL + "')");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("deleting the product deletes its attributes")
    void cascada() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_suplemento (url, subtipo_id, tamanio_familia, tamanio_valor) "
                        + "SELECT '" + URL + "', id, 'MASA', 1000 FROM suplemento_subtipo WHERE nombre = 'Creatina'");
                st.execute("DELETE FROM productos WHERE url = '" + URL + "'");
                assertThat(valor(st, "SELECT count(*) FROM producto_attr_suplemento")).isEqualTo("0");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented rollback removes both tables and leaves V153 intact")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_suplemento (url, subtipo_id) "
                        + "SELECT '" + URL + "', id FROM suplemento_subtipo WHERE nombre = 'Zinc'");

                st.execute(DocumentedRollback.sqlFor("V154"));

                assertThat(existeTabla(st, "producto_attr_suplemento")).isFalse();
                assertThat(existeTabla(st, "suplemento_subtipo")).isFalse();
                assertThat(existeTabla(st, "producto_visual")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static void sembrar(Statement st) throws SQLException {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES ('" + URL + "', 'Sitio', 'Producto', 1000, 'suplementos', 'Creatina')");
    }

    private static void assertRechaza(Statement st, String restriccion, String sql) throws SQLException {
        st.execute("SAVEPOINT s");
        assertThatThrownBy(() -> st.execute(sql)).isInstanceOf(SQLException.class)
                .hasMessageContaining(restriccion);
        st.execute("ROLLBACK TO SAVEPOINT s");
    }

    private static String valor(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as(sql).isTrue();
            return rs.getString(1);
        }
    }

    private static boolean existeTabla(Statement st, String tabla) throws SQLException {
        return Integer.parseInt(valor(st, "SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = '" + tabla + "'")) > 0;
    }
}

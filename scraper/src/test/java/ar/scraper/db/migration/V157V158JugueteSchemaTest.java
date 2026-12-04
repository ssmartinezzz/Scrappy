package ar.scraper.db.migration;

import ar.scraper.atributos.FranquiciaDeJuguete;
import ar.scraper.classification.BrandExtractor;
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

@DisplayName("V157 and V158 migrations — every brand has a marca row, the franchise lookup mirrors its Java owner")
class V157V158JugueteSchemaTest extends PostgresTestBase {

    private static final String URL = "https://v158.test/p";

    private List<String> nombres(String tabla) throws SQLException {
        List<String> nombres = new ArrayList<>();
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT nombre FROM " + tabla)) {
            while (rs.next()) nombres.add(rs.getString(1));
        }
        return nombres;
    }

    @Test
    @DisplayName("every toy brand is a marca row from V157; the general ones are seeded at boot by MarcaSeeder")
    void todaMarcaDeJuguetesTieneFila() throws Exception {
        List<String> marcas = BrandExtractor.MARCAS;
        assertThat(nombres("marca")).containsAll(marcas.subList(marcas.indexOf("Funko"), marcas.size()));
    }

    @Test
    @DisplayName("franquicia_juguete is exactly the franchise vocabulary the extractor can emit")
    void franquiciaIgualAlVocabulario() throws Exception {
        assertThat(nombres("franquicia_juguete"))
                .containsExactlyInAnyOrderElementsOf(FranquiciaDeJuguete.vocabularioCompleto());
    }

    @Test
    @DisplayName("the attribute row cascades with its product")
    void cascada() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_juguete (url, franquicia_id) SELECT '" + URL
                        + "', id FROM franquicia_juguete WHERE nombre = 'Marvel'");
                st.execute("DELETE FROM productos WHERE url = '" + URL + "'");
                try (ResultSet rs = st.executeQuery("SELECT count(*) FROM producto_attr_juguete")) {
                    rs.next();
                    assertThat(rs.getInt(1)).isZero();
                }
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented V158 rollback removes both tables and keeps V156 intact")
    void rollbackV158() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("INSERT INTO producto_attr_juguete (url, franquicia_id) SELECT '" + URL
                        + "', id FROM franquicia_juguete WHERE nombre = 'Disney'");

                st.execute(DocumentedRollback.sqlFor("V158"));

                for (String tabla : List.of("producto_attr_juguete", "franquicia_juguete")) {
                    assertThat(existeTabla(st, tabla)).as(tabla).isFalse();
                }
                assertThat(existeTabla(st, "producto_attr_calzado")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented V157 rollback clears the toy brands from products before dropping their marca rows")
    void rollbackV157() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);
                st.execute("UPDATE productos SET marca = 'Funko' WHERE url = '" + URL + "'");

                st.execute(DocumentedRollback.sqlFor("V157"));

                try (ResultSet rs = st.executeQuery("SELECT marca FROM productos WHERE url = '" + URL + "'")) {
                    rs.next();
                    assertThat(rs.getString(1)).isNull();
                }
                try (ResultSet rs = st.executeQuery("SELECT count(*) FROM marca WHERE nombre = 'Funko'")) {
                    rs.next();
                    assertThat(rs.getInt(1)).isZero();
                }
                try (ResultSet rs = st.executeQuery("SELECT count(*) FROM marca WHERE nombre = 'Nike'")) {
                    rs.next();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }
            } finally {
                c.rollback();
            }
        }
    }

    private static void sembrar(Statement st) throws SQLException {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES ('" + URL + "', 'Sitio', 'Producto', 1000, 'juguetes', 'Juguete')");
    }

    private static boolean existeTabla(Statement st, String tabla) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = '" + tabla + "'")) {
            rs.next();
            return rs.getInt(1) > 0;
        }
    }
}

package ar.scraper.db.migration;

import ar.scraper.atributos.TaxonomiaDeSuplementos;
import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V178 — the supplement subtypes of the stack builder")
class V178SuplementoSubtiposTest extends PostgresTestBase {

    private static final String MIGRACION = "/db/migration/V178__suplemento_subtipos_del_armador.sql";
    private static final String URL = "https://v178.test/p";

    @Test
    @DisplayName("the seeded lookup is exactly the subtipos TaxonomiaDeSuplementos declares")
    void lookupIgualALaTaxonomia() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(subtipos(st)).containsExactlyElementsOf(TaxonomiaDeSuplementos.subtipos());
        }
    }

    @Test
    @DisplayName("the migration drops the derived rows so the boot refill recomputes every product")
    void vaciaLasFilasDerivadas() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);

                st.execute(migracion());

                assertThat(filas(st)).isZero();
                assertThat(subtipos(st)).hasSize(43);
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the documented rollback restores the old vocabulary and the V154 rollback still composes")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);

                st.execute(DocumentedRollback.sqlFor("V178"));

                assertThat(filas(st)).isZero();
                assertThat(subtipos(st)).hasSize(33)
                        .contains("Snack Proteico", "Avena / Harina", "Infusiones")
                        .doesNotContain("Geles", "Proteína Vegana");

                st.execute(DocumentedRollback.sqlFor("V154"));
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
        st.execute("INSERT INTO producto_attr_suplemento (url, subtipo_id) "
                + "SELECT '" + URL + "', id FROM suplemento_subtipo WHERE nombre = 'Geles'");
    }

    private static List<String> subtipos(Statement st) throws SQLException {
        List<String> nombres = new ArrayList<>();
        try (ResultSet rs = st.executeQuery("SELECT nombre FROM suplemento_subtipo ORDER BY id")) {
            while (rs.next()) nombres.add(rs.getString(1));
        }
        return nombres;
    }

    private static int filas(Statement st) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT count(*) FROM producto_attr_suplemento")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static String migracion() throws IOException {
        try (InputStream in = Objects.requireNonNull(V178SuplementoSubtiposTest.class.getResourceAsStream(MIGRACION))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

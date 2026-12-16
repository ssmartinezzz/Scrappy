package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Categorías de indumentaria")
@DisplayName("V175 — Corbata and Body are seeded as indumentaria, and the documented rollback removes them")
class V175CategoriasCorbataBodyTest extends PostgresTestBase {

    private static final String NUEVAS = "('Corbata', 'Body')";
    private static final String URL = "https://v175.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("both categories exist and belong to indumentaria")
    void sembradas() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN " + NUEVAS)).containsExactlyInAnyOrder("Corbata", "Body");
            assertThat(columna(st, "SELECT categoria || '/' || rubro FROM categoria_rubro WHERE categoria IN " + NUEVAS))
                    .containsExactlyInAnyOrder("Corbata/indumentaria", "Body/indumentaria");
        }
    }

    @Test
    @DisplayName("the rollback moves the products and their segment to Otros, drops the price stats of the retired nodes and deletes both categories")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                insertar(st, "corbata", "Corbata");
                insertar(st, "body", "Body");
                insertar(st, "remera", "Remera");
                st.executeUpdate("INSERT INTO segmento_precio_stats (segmento_id) SELECT id FROM segmento WHERE slug = 'corbata'");
                st.executeUpdate("UPDATE productos SET ml_segmento_id = segmento_id WHERE url = '" + URL + "corbata'");

                st.execute(DocumentedRollback.sqlFor("V175"));

                assertThat(columna(st, "SELECT p.categoria || '/' || s.slug FROM productos p JOIN segmento s ON s.id = p.segmento_id "
                        + "WHERE p.url LIKE '" + URL + "%' ORDER BY p.url")).containsExactly("Otros/otros", "Otros/otros", "Remera/remera");
                assertThat(columna(st, "SELECT url FROM productos WHERE ml_segmento_id IS NOT NULL AND url LIKE '" + URL + "%'")).isEmpty();
                assertThat(columna(st, "SELECT slug FROM segmento WHERE slug IN ('corbata', 'body')")).isEmpty();
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN " + NUEVAS)).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }

    private static void insertar(Statement st, String id, String categoria) throws Exception {
        st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, segmento_id) VALUES ('" + URL + id
                + "', 'Equus', 'Producto de prueba', 1000, 'indumentaria', '" + categoria + "', segmento_asegurar('" + categoria + "', NULL, NULL))");
    }
}

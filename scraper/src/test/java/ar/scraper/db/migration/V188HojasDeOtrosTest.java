package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Hojas de Otros")
@DisplayName("V188 — categorias and leaf mappings for Otros, and its documented rollback")
class V188HojasDeOtrosTest extends PostgresTestBase {

    private static final String URL = "https://v188.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    private static final String HOJA = "SELECT coalesce(categoria, 'NULL') FROM sitio_categoria WHERE (sitio_key, origen_id) IN "
            + "(('oncity', 208), ('oncity', 389), ('easy', 522), ('easy', 589)) ORDER BY sitio_key, origen_id";

    private static String migracion() throws Exception {
        try (InputStream in = V188HojasDeOtrosTest.class.getResourceAsStream("/db/migration/V188__hojas_de_otros.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("the five categorias have their rubro and only the homogeneous leaves are mapped")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT rubro FROM categoria_rubro WHERE categoria IN ('Higiene Personal', 'Seguridad del Hogar', "
                    + "'Burlete') ORDER BY categoria")).containsExactly("construccion", "belleza", "hogar");
            c.setAutoCommit(false);
            try {
                st.execute(migracion());
                assertThat(columna(st, HOJA)).containsExactly("Soga y Cadena", "Higiene Personal", "Seguridad del Hogar");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the rollback returns the rows to Otros and the leaves to what they were")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(migracion());
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES ('" + URL
                        + "cepillo', 'Easy', 'Producto de prueba', 1000, 'belleza', 'Higiene Personal')");

                st.execute(DocumentedRollback.sqlFor("V188"));

                assertThat(columna(st, "SELECT categoria || '/' || rubro FROM productos WHERE url LIKE '" + URL + "%'"))
                        .containsExactly("Otros/hogar");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Higiene Personal', 'Burlete')")).isEmpty();
                assertThat(columna(st, HOJA)).containsExactly("NULL", "Otros", "NULL");
            } finally {
                c.rollback();
            }
        }
    }
}

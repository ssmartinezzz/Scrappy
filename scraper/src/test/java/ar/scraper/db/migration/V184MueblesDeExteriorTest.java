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
@Feature("Muebles de exterior")
@DisplayName("V184 — outdoor furniture vocabulary and its documented rollback")
class V184MueblesDeExteriorTest extends PostgresTestBase {

    private static final String URL = "https://v184.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("the new categorias are hogar, Silla gains Banqueta y Taburete and the retired subs lose their chips")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT categoria FROM categoria_rubro WHERE rubro = 'hogar' AND sub_categoria = '' AND categoria IN "
                    + "('Mesa de Exterior', 'Silla de Exterior', 'Sillón de Exterior', 'Juego de Jardín', 'Juego de Comedor')"))
                    .hasSize(5);
            assertThat(columna(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Silla' AND sub_categoria = 'Banqueta y Taburete'"))
                    .containsExactly("hogar");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Juego de Jardín' ORDER BY orden"))
                    .containsExactly("Comedor", "Living", "Bistró");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE sub_categoria IN "
                    + "('Juego de Comedor', 'Mesa Plegable y de Exterior', 'Sillón de Exterior')")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback returns the rows, their segments and the chips and removes the new categorias")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES ('" + URL
                        + "jardin', 'Easy', 'Producto de prueba', 1000, 'hogar', 'Mesa')");
                st.executeUpdate("UPDATE productos SET categoria = 'Juego de Jardín', sub_categoria = 'Living' WHERE url = '" + URL + "jardin'");

                st.execute(DocumentedRollback.sqlWithNewer("V184"));

                assertThat(columna(st, "SELECT categoria || '/' || coalesce(sub_categoria, '') FROM productos WHERE url = '" + URL + "jardin'"))
                        .containsExactly("Mueble de Exterior/");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Juego de Jardín', 'Juego de Comedor')")).isEmpty();
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Sillón' AND sub_categoria = 'Sillón de Exterior'"))
                        .hasSize(1);
            } finally {
                c.rollback();
            }
        }
    }
}

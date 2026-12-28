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
@Feature("Muebles partidos")
@DisplayName("V185 — split furniture vocabulary and its documented rollback")
class V185MueblesPartidosTest extends PostgresTestBase {

    private static final String URL = "https://v185.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("the seven new categorias are hogar, only kitchen furniture keeps chips")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT categoria FROM categoria_rubro WHERE rubro = 'hogar' AND sub_categoria = '' AND categoria IN "
                    + "('Mueble de Cocina', 'Rack de TV', 'Mesa de Luz', 'Cómoda y Chifonier', 'Biblioteca', 'Vajillero y Aparador', 'Zapatero')"))
                    .hasSize(7);
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Mueble de Cocina' ORDER BY orden"))
                    .containsExactly("Cocina Modular", "Alacena", "Bajo Mesada", "Despensero", "Mesada", "Portahorno");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Mueble' "
                    + "OR (categoria = 'Mesa' AND sub_categoria = 'Mesada')")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback returns the rows with their subs and restores the chips")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                for (String fila : List.of("rack", "mesada")) {
                    st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES ('" + URL
                            + fila + "', 'Easy', 'Producto de prueba', 1000, 'hogar', 'Mesa')");
                }
                st.executeUpdate("UPDATE productos SET categoria = 'Rack de TV' WHERE url = '" + URL + "rack'");
                st.executeUpdate("UPDATE productos SET categoria = 'Mueble de Cocina', sub_categoria = 'Mesada' WHERE url = '" + URL + "mesada'");

                st.execute(DocumentedRollback.sqlFor("V185"));

                assertThat(columna(st, "SELECT categoria || '/' || coalesce(sub_categoria, '') FROM productos WHERE url LIKE '" + URL + "%' ORDER BY url"))
                        .containsExactly("Mesa/Mesada", "Mueble/Rack de TV");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Rack de TV', 'Mueble de Cocina')")).isEmpty();
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Mueble'")).hasSize(13);
            } finally {
                c.rollback();
            }
        }
    }
}

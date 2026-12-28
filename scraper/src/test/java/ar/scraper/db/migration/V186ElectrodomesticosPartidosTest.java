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
@Feature("Electrodomésticos partidos")
@DisplayName("V186 — split appliance vocabulary and its documented rollback")
class V186ElectrodomesticosPartidosTest extends PostgresTestBase {

    private static final String URL = "https://v186.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("the new categorias are electrodomesticos except Cuidado Personal, with their chips")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT rubro FROM categoria_rubro WHERE categoria IN ('Cafetera', 'Cuidado Personal', 'Extractor') "
                    + "ORDER BY categoria")).containsExactly("electrodomesticos", "belleza", "electrodomesticos");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cafetera' ORDER BY orden"))
                    .containsExactly("Express", "Cápsulas", "Filtro", "Molinillo", "Espumador");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Lavarropas' ORDER BY orden"))
                    .containsExactly("Lavarropas", "Lavasecarropas");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Calefactor'")).hasSize(12);
        }
    }

    @Test
    @DisplayName("the rollback returns the rows with their old subs and restores the chips")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                for (String fila : List.of("horno", "secador")) {
                    st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES ('" + URL
                            + fila + "', 'Easy', 'Producto de prueba', 1000, 'electrodomesticos', 'Heladera')");
                }
                st.executeUpdate("UPDATE productos SET categoria = 'Horno' WHERE url = '" + URL + "horno'");
                st.executeUpdate("UPDATE productos SET categoria = 'Cuidado Personal', sub_categoria = 'Secador de Pelo', rubro = 'belleza' "
                        + "WHERE url = '" + URL + "secador'");

                st.execute(DocumentedRollback.sqlFor("V186"));

                assertThat(columna(st, "SELECT categoria || '/' || sub_categoria || '/' || rubro FROM productos WHERE url LIKE '" + URL
                        + "%' ORDER BY url")).containsExactly("Cocina y Horno/Horno/electrodomesticos",
                        "Pequeño Electrodoméstico/Secador de Pelo/electrodomesticos");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Horno', 'Cuidado Personal')")).isEmpty();
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Pequeño Electrodoméstico'")).hasSize(13);
            } finally {
                c.rollback();
            }
        }
    }
}

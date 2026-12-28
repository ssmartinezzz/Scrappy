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
@Feature("Obra y auto partidos")
@DisplayName("V187 — split lighting and tyre vocabulary and its documented rollback")
class V187ObraYAutoPartidosTest extends PostgresTestBase {

    private static final String URL = "https://v187.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("lighting is construccion, tyres are hogar, and the old lighting chips are gone")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT rubro FROM categoria_rubro WHERE categoria IN ('Lamparita', 'Neumático', 'Reflector') "
                    + "ORDER BY categoria")).containsExactly("construccion", "hogar", "construccion");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Tira LED y Accesorio de Iluminación' "
                    + "ORDER BY orden")).containsExactly("Tira", "Fuente y Driver", "Portalámpara", "Riel");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Iluminación'")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback returns the rows to their old categoria and restores the chips")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                for (String fila : List.of("neumatico", "reflector")) {
                    st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES ('" + URL
                            + fila + "', 'Easy', 'Producto de prueba', 1000, 'construccion', 'Iluminación')");
                }
                st.executeUpdate("UPDATE productos SET categoria = 'Reflector' WHERE url = '" + URL + "reflector'");
                st.executeUpdate("UPDATE productos SET categoria = 'Neumático', rubro = 'hogar' WHERE url = '" + URL + "neumatico'");

                st.execute(DocumentedRollback.sqlFor("V187"));

                assertThat(columna(st, "SELECT categoria || '/' || sub_categoria || '/' || rubro FROM productos WHERE url LIKE '" + URL
                        + "%' ORDER BY url")).containsExactly("Accesorio de Auto/Neumático y Rueda/hogar",
                        "Iluminación/Reflector/construccion");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Reflector', 'Neumático')")).isEmpty();
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Iluminación'")).hasSize(14);
            } finally {
                c.rollback();
            }
        }
    }
}

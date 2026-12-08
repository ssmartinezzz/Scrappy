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
@Feature("Subcategorías de hogar")
@DisplayName("V162 — the nine hogar categorias get their sub vocabulary and chips, and the documented rollback empties what it seeded")
class V162SubcategoriaHogarMenajeTest extends PostgresTestBase {

    private static final String URL = "https://v162.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("each categoria carries its chips in order and every chip refers to a seeded sub")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Termo y Botella' ORDER BY orden"))
                    .containsExactly("Botella", "Vaso y Taza", "Termo", "Bidón y Cantimplora");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cama' ORDER BY orden"))
                    .containsExactly("Sommier y Colchón", "Cama y Plataforma", "Cama Nido y Box", "Base de Sommier", "Cama Infantil");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Bazar', 'Decoración', 'Termo y Botella', "
                    + "'Mesa', 'Cortina', 'Caja y Canasto', 'Sillón', 'Cama', 'Grifería', 'Maceta')")).containsExactly("64");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Maceta' ORDER BY orden").subList(0, 2))
                    .containsExactly("Plástico", "Cerámica");
            assertThat(columna(st, "SELECT count(DISTINCT categoria) FROM sub_categoria_chip WHERE categoria IN ('Bazar', 'Decoración', "
                    + "'Termo y Botella', 'Mesa', 'Cortina', 'Caja y Canasto', 'Sillón', 'Cama', 'Grifería', 'Maceta')")).containsExactly("10");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs of those categorias, drops their chips and the sub rows nobody else uses")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "gri', 'Easy', "
                        + "'Grifería Cocina Monocomando', 1000, 'construccion', 'Grifería', 'Cocina')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "baz', 'Easy', "
                        + "'Vaso Alto', 1000, 'hogar', 'Bazar', 'Vaso y Copa')");

                st.execute(DocumentedRollback.sqlFor("V162"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "gri'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "baz'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Bazar', 'Decoración', 'Termo y Botella', "
                        + "'Mesa', 'Cortina', 'Caja y Canasto', 'Sillón', 'Cama', 'Grifería', 'Maceta')")).containsExactly("0");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Vaso y Copa', 'Canilla de Riego', 'Sommier y Colchón')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

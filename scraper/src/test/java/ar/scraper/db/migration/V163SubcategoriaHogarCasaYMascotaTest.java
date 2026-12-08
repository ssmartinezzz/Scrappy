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
@DisplayName("V163 — nine more hogar categorias get their sub vocabulary and chips, and the documented rollback empties what it seeded")
class V163SubcategoriaHogarCasaYMascotaTest extends PostgresTestBase {

    private static final String URL = "https://v163.test/";
    private static final String CATEGORIAS = "'Toalla', 'Artículo de Limpieza', 'Accesorio de Auto', 'Estantería', 'Accesorio de Baño', "
            + "'Parrilla', 'Accesorio para Mascota', 'Cama para Mascota', 'Máquina de Jardín'";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("each categoria carries its chips in order, every chip refers to a seeded sub and Alimento para Mascota has none")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Parrilla' ORDER BY orden"))
                    .containsExactly("Accesorio de Asado", "Parrilla a Carbón y Leña", "Fogón y Brasero", "Kamado y Ahumador",
                            "Combustible y Ahumado", "Parrilla Eléctrica", "Parrilla a Gas");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cama para Mascota' ORDER BY orden"))
                    .containsExactly("Cama y Almohadón", "Colchoneta y Manta", "Cucha y Casa", "Moisés y Catre");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("71");
            assertThat(columna(st, "SELECT count(DISTINCT categoria) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("9");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Alimento para Mascota', 'Alfombra')")).containsExactly("0");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs of those categorias, drops their chips and the sub rows nobody else uses")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "par', 'Easy', "
                        + "'Parrilla a Gas Weber', 1000, 'hogar', 'Parrilla', 'Parrilla a Gas')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "jar', 'Easy', "
                        + "'Cortadora de Cesped', 1000, 'hogar', 'Máquina de Jardín', 'Cortadora de Césped')");

                st.execute(DocumentedRollback.sqlFor("V163"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "par'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "jar'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("0");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Kamado y Ahumador', 'Cortadora de Césped', 'Cortacerco y Podadora')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

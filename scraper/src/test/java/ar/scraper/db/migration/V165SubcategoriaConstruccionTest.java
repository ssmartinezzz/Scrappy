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
@Feature("Subcategorías de construcción")
@DisplayName("V165 — ten construccion categorias get their sub vocabulary and chips, and the documented rollback empties what it seeded")
class V165SubcategoriaConstruccionTest extends PostgresTestBase {

    private static final String URL = "https://v165.test/";
    private static final String CATEGORIAS = "'Pintura', 'Impermeabilizante', 'Accesorio de Caño', 'Herraje', "
            + "'Herramienta Eléctrica', 'Revestimiento', 'Tornillo', 'Llave de Luz', 'Fijación'";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("each categoria carries its chips in order, every chip refers to a seeded sub, Accesorio de Pintura, Taladro and Accesorio de Herramienta have none")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Llave de Luz' ORDER BY orden"))
                    .containsExactly("Línea Armada", "Tapa y Placa", "Tomacorriente", "Interruptor y Pulsador");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Tornillo' ORDER BY orden"))
                    .containsExactly("Tornillo para Madera", "Tornillo para Drywall y Steel Framing", "Bulón y Perno", "Tornillo para Chapa",
                            "Tirafondo", "Kit de Tornillos y Tarugos");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("74");
            assertThat(columna(st, "SELECT count(DISTINCT categoria) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("9");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Accesorio de Pintura', 'Taladro', 'Accesorio de Herramienta')")).containsExactly("0");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs of those categorias, drops their chips and the sub rows nobody else uses")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "lat', 'Easy', "
                        + "'Latex Interior Blanco 20 Lts', 1000, 'construccion', 'Pintura', 'Látex')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "cod', 'Easy', "
                        + "'Codo 90 Polipropileno', 1000, 'construccion', 'Accesorio de Caño', 'Codo y Curva')");

                st.execute(DocumentedRollback.sqlFor("V165"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "lat'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "cod'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("0");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Látex', 'Codo y Curva', 'Línea Armada')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

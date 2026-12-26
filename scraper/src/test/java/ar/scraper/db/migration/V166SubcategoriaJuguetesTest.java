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
@Feature("Subcategorías de juguetes")
@DisplayName("V166 — Artículo de Bebé and Figura Coleccionable get their sub vocabulary and chips, and the documented rollback empties what it seeded")
class V166SubcategoriaJuguetesTest extends PostgresTestBase {

    private static final String URL = "https://v166.test/";
    private static final String CATEGORIAS = "'Artículo de Bebé', 'Figura Coleccionable'";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("each categoria carries its chips in order, every chip refers to a seeded sub, Juguete, Peluche and Juego de Mesa have none")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Figura Coleccionable' ORDER BY orden"))
                    .containsExactly("Amiibo", "Figura Mini de Videojuego", "Blind Box y Miniatura", "Figura Articulada",
                            "Figura de Premio", "Estatua y Diorama", "Model Kit");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria = 'Artículo de Bebé'")).containsExactly("14");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("21");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Juguete', 'Peluche', 'Juego de Mesa')")).containsExactly("0");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs of those categorias, drops their chips and the sub rows nobody else uses")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "coc', 'Oncity', "
                        + "'Cochecito de Paseo Bebesit', 1000, 'juguetes', 'Artículo de Bebé', 'Cochecito y Coche')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "ami', 'Hadriatica', "
                        + "'Amiibo Kirby', 1000, 'juguetes', 'Figura Coleccionable', 'Amiibo')");

                st.execute(DocumentedRollback.sqlWithNewer("V166"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "coc'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "ami'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN (" + CATEGORIAS + ")")).containsExactly("0");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Cochecito y Coche', 'Amiibo', 'Estatua y Diorama')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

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
@Feature("Subcategorías de calzado")
@DisplayName("V169 — Botines and Ojotas get their sub vocabulary and chips, and the documented rollback empties what it seeded")
class V169SubcategoriaCalzadoTest extends PostgresTestBase {

    private static final String URL = "https://v169.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("both categorias carry their chips in order and every chip points at a sub_categoria row")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Botines' ORDER BY orden"))
                    .containsExactly("campo", "césped sintético", "futsal");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Ojotas' ORDER BY orden"))
                    .containsExactly("ojota", "slide", "sandalia", "clog");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs and chips it seeded")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "oj', 'Oncity', "
                        + "'Ojotas Havaianas Slim Mujer', 1000, 'indumentaria', 'Ojotas', 'ojota')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "bo', 'Oncity', "
                        + "'Botines Umbro Chut Society', 1000, 'indumentaria', 'Botines', 'césped sintético')");

                st.execute(DocumentedRollback.sqlFor("V169"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "oj'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "bo'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Botines', 'Ojotas')")).containsExactly("0");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('ojota', 'slide', 'sandalia', 'clog', 'césped sintético')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

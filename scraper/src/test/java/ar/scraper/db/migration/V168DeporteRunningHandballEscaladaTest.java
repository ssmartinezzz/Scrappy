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
@Feature("Deporte")
@DisplayName("V168 — the deporte domain knows running, handball and escalada, and the documented rollback removes them")
class V168DeporteRunningHandballEscaladaTest extends PostgresTestBase {

    private static final String URL = "https://v168.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("the three sports are rows of the domain table so a product can reference them")
    void seeded() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT codigo || '=' || nombre FROM deporte WHERE codigo IN ('running', 'handball', 'escalada') ORDER BY codigo"))
                    .containsExactly("escalada=Escalada", "handball=Handball", "running=Running");
        }
    }

    @Test
    @DisplayName("the rollback clears the deporte of the rows that took the new sports, keeps the older sports and drops the three rows")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, categoria, deporte) VALUES ('" + URL + "run', 'Oncity', "
                        + "'Calza Running Termica', 1000, 'Calza', 'running')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, categoria, deporte) VALUES ('" + URL + "fut', 'Oncity', "
                        + "'Camiseta Futbol', 1000, 'Remera', 'futbol')");

                st.execute(DocumentedRollback.sqlFor("V168"));

                assertThat(columna(st, "SELECT coalesce(deporte, 'NULL') FROM productos WHERE url = '" + URL + "run'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(deporte, 'NULL') FROM productos WHERE url = '" + URL + "fut'")).containsExactly("futbol");
                assertThat(columna(st, "SELECT codigo FROM deporte WHERE codigo IN ('running', 'handball', 'escalada')")).isEmpty();
                assertThat(columna(st, "SELECT count(*) FROM deporte WHERE codigo = 'futbol'")).containsExactly("1");
            } finally {
                c.rollback();
            }
        }
    }
}

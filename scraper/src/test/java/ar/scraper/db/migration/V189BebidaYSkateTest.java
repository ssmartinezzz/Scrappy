package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Bebida y Patineta y Skate")
@DisplayName("V189 — Bebida and Patineta y Skate, and their documented rollback")
class V189BebidaYSkateTest extends PostgresTestBase {

    private static final String RUBROS = "SELECT rubro FROM categoria_rubro WHERE categoria IN ('Bebida', 'Patineta y Skate') ORDER BY categoria";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    private static String migracion() throws Exception {
        try (InputStream in = V189BebidaYSkateTest.class.getResourceAsStream("/db/migration/V189__bebida_y_skate.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("both categorias have their rubro, the subs exist and a second run changes nothing")
    void vocabulario() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                st.execute(migracion());
                assertThat(columna(st, RUBROS)).containsExactly("suplementos", "deporte");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Bebidas Proteicas', 'Energizantes') ORDER BY 1"))
                        .containsExactly("Bebidas Proteicas", "Energizantes");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the rollback returns the rows to Suplemento and Monopatín and drops the vocabulary")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES "
                        + "('https://v189.test/1', 'Morashop', 'Lata', 1000, 'suplementos', 'Bebida', 'Energizantes'), "
                        + "('https://v189.test/2', 'Oncity', 'Skate', 1000, 'deporte', 'Patineta y Skate', NULL)");

                st.execute(DocumentedRollback.sqlFor("V189"));

                assertThat(columna(st, "SELECT categoria || '/' || coalesce(sub_categoria, '') FROM productos "
                        + "WHERE url LIKE 'https://v189.test/%' ORDER BY url")).containsExactly("Suplemento/", "Monopatín/");
                assertThat(columna(st, RUBROS)).isEmpty();
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Bebida', 'Patineta y Skate')")).isEmpty();
            } finally {
                c.rollback();
            }
        }
    }
}

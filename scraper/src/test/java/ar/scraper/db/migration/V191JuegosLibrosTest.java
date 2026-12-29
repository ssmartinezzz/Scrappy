package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Rompecabezas, Juego de Mesa, Libro y Golosinas")
@DisplayName("V191 — puzzles, board game, book and candy subs, and the documented rollback")
class V191JuegosLibrosTest extends PostgresTestBase {

    private static final String HOJAS = "SELECT coalesce(categoria, '-') || '/' || coalesce(sub_categoria, '') FROM sitio_categoria "
            + "WHERE sitio_key = 'elmundodeljuguete' AND origen_id IN (49, 51) ORDER BY origen_id";
    private static final String SEMILLA = "INSERT INTO sitio_categoria (sitio_key, origen_id, nombre, categoria) VALUES "
            + "('elmundodeljuguete', 49, 'Rompecabezas', 'Juguete'), ('elmundodeljuguete', 51, 'Estrategia', 'Juego de Mesa') ON CONFLICT DO NOTHING";
    private static final String PRODUCTOS = "SELECT categoria || '/' || coalesce(sub_categoria, '') || '/' || rubro FROM productos "
            + "WHERE url LIKE 'https://v191.test/%' ORDER BY url";
    private static final String SUBS = "SELECT categoria || ':' || count(*) FROM sub_categoria_chip "
            + "WHERE categoria IN ('Rompecabezas', 'Juego de Mesa', 'Libro', 'Alimentos') GROUP BY categoria";

    private interface Prueba {
        void correr(JdbcTemplate jdbc) throws Exception;
    }

    private void enTransaccion(Prueba prueba) throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try {
                prueba.correr(new JdbcTemplate(new SingleConnectionDataSource(c, true)));
            } finally {
                c.rollback();
            }
        }
    }

    private static String migracion() throws Exception {
        try (InputStream in = V191JuegosLibrosTest.class.getResourceAsStream("/db/migration/V191__juegos_libros_y_golosinas.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> columna(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForList(sql, String.class);
    }

    @Test
    @DisplayName("seeds the subs, sends candy to juguetes and points the leaves at them, also on a second run")
    void vocabulario() throws Exception {
        enTransaccion(jdbc -> {
            jdbc.execute(SEMILLA);
            jdbc.execute(migracion());
            assertThat(columna(jdbc, SUBS)).containsExactlyInAnyOrder("Rompecabezas:6", "Juego de Mesa:12", "Libro:9", "Alimentos:1");
            assertThat(columna(jdbc, "SELECT categoria || '/' || sub_categoria || '/' || rubro FROM categoria_rubro WHERE categoria IN ('Rompecabezas', 'Alimentos')"))
                    .containsExactlyInAnyOrder("Rompecabezas//juguetes", "Alimentos//suplementos", "Alimentos/Golosinas/juguetes");
            assertThat(columna(jdbc, HOJAS)).containsExactly("Rompecabezas/", "Juego de Mesa/Estrategia");
        });
    }

    @Test
    @DisplayName("the rollback restores the leaves, moves the products back and drops the vocabulary but keeps Manga")
    void rollback() throws Exception {
        enTransaccion(jdbc -> {
            jdbc.execute(SEMILLA);
            jdbc.execute(migracion());
            jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES "
                    + "('https://v191.test/1', 'Oncity', 'Puzzle', 1000, 'juguetes', 'Rompecabezas', 'Hasta 100 Piezas'), "
                    + "('https://v191.test/2', 'Oncity', 'Catan', 1000, 'juguetes', 'Juego de Mesa', 'Estrategia'), "
                    + "('https://v191.test/3', 'Hadriatica', 'Pez', 1000, 'juguetes', 'Alimentos', 'Golosinas'), "
                    + "('https://v191.test/4', 'Hadriatica', 'Naruto 01', 1000, 'libros', 'Libro', 'Manga')");

            jdbc.execute(DocumentedRollback.sqlFor("V191"));

            assertThat(columna(jdbc, PRODUCTOS)).containsExactly(
                    "Juego de Mesa//juguetes", "Juego de Mesa//juguetes", "Alimentos//suplementos", "Libro/Manga/libros");
            assertThat(columna(jdbc, HOJAS)).containsExactly("Juguete/", "Juego de Mesa/");
            assertThat(columna(jdbc, SUBS)).isEmpty();
            assertThat(columna(jdbc, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Manga', 'Novela', 'Golosinas')")).containsExactly("Manga");
            assertThat(columna(jdbc, "SELECT nombre FROM categoria WHERE nombre = 'Rompecabezas'")).isEmpty();
        });
    }
}

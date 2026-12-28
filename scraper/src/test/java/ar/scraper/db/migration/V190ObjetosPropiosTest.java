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
@Feature("Mate, Valija, Casco y Dock y Hub")
@DisplayName("V190 — four new categorias with their store leaves, and the documented rollback")
class V190ObjetosPropiosTest extends PostgresTestBase {

    private static final String NUEVAS = "('Mate', 'Valija', 'Casco', 'Dock y Hub')";
    private static final String HOJAS = "SELECT coalesce(categoria, '-') || '/' || coalesce(sub_categoria, '') FROM sitio_categoria "
            + "WHERE (sitio_key, origen_id) IN (('cetrogar', 205), ('oncity', 535), ('tazasrayuela', 4406548)) ORDER BY sitio_key";
    private static final String SEMILLA = "INSERT INTO sitio_categoria (sitio_key, origen_id, nombre) VALUES ('cetrogar', 205, 'Cascos'), "
            + "('oncity', 535, 'Valijas'), ('tazasrayuela', 4406548, 'Almohadon matero') ON CONFLICT DO NOTHING";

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
        try (InputStream in = V190ObjetosPropiosTest.class.getResourceAsStream("/db/migration/V190__mate_valija_casco_dock.sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> columna(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForList(sql, String.class);
    }

    @Test
    @DisplayName("each categoria has its rubro and the leaves point at it, also on a second run")
    void vocabulario() throws Exception {
        enTransaccion(jdbc -> {
            jdbc.execute(SEMILLA);
            jdbc.execute(migracion());
            assertThat(columna(jdbc, "SELECT categoria || '/' || rubro FROM categoria_rubro WHERE categoria IN " + NUEVAS))
                    .containsExactlyInAnyOrder("Mate/hogar", "Valija/indumentaria", "Casco/deporte", "Dock y Hub/tecnologia");
            assertThat(columna(jdbc, HOJAS)).containsExactly("Casco/", "Valija/", "Almohadón/");
        });
    }

    @Test
    @DisplayName("the rollback restores the leaves, moves the products back and drops the vocabulary")
    void rollback() throws Exception {
        enTransaccion(jdbc -> {
            jdbc.execute(SEMILLA);
            jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES "
                    + "('https://v190.test/1', 'Oncity', 'Mate', 1000, 'hogar', 'Mate'), "
                    + "('https://v190.test/2', 'Oncity', 'Valija', 1000, 'indumentaria', 'Valija'), "
                    + "('https://v190.test/3', 'Oncity', 'Casco', 1000, 'deporte', 'Casco'), "
                    + "('https://v190.test/4', 'Oncity', 'Hub', 1000, 'tecnologia', 'Dock y Hub')");

            jdbc.execute(DocumentedRollback.sqlFor("V190"));

            assertThat(columna(jdbc, "SELECT categoria || '/' || coalesce(sub_categoria, '') FROM productos WHERE url LIKE 'https://v190.test/%' ORDER BY url"))
                    .containsExactly("Bazar/Mate y Accesorios", "Bolso/", "Accesorio Deportivo/", "Otros/");
            assertThat(columna(jdbc, HOJAS)).containsExactly("Accesorio de Auto/Accesorio de Moto", "Bolso/", "Bazar/Mate y Accesorios");
            assertThat(columna(jdbc, "SELECT nombre FROM categoria WHERE nombre IN " + NUEVAS)).isEmpty();
        });
    }
}

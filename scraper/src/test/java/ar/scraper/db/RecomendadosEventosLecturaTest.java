package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.UsuarioDePrueba;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeedbackPort — read of recomendacion_evento")
class RecomendadosEventosLecturaTest extends PostgresTestBase {

    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");

    private JdbcTemplate jdbc;
    private FeedbackPort feedback;
    private UUID ana;
    private UUID beto;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource());
        feedback = TestDatabaseServices.create(dataSource()).feedback();
        ana = UsuarioDePrueba.crear(dataSource(), "ana");
        beto = UsuarioDePrueba.crear(dataSource(), "beto");
    }

    private void insertar(UUID usuario, String url, String tipo, Integer dwell, Integer posicion, long segundos) {
        jdbc.update("""
                INSERT INTO recomendacion_evento (usuario_id, producto_url, tipo, dwell_ms, posicion, ocurrido_en)
                VALUES (?, ?, ?, ?, ?, ?)
                """, usuario, url, tipo, dwell, posicion, java.sql.Timestamp.from(T0.plusSeconds(segundos)));
    }

    @Test
    void emptyTableReadsAsEmptyList() {
        assertThat(feedback.obtenerRecomendacionEventos(100)).isEmpty();
    }

    @Test
    void readsEveryUsersEventsOldestFirstWithAllColumns() {
        insertar(beto, "https://t/b", "like", null, null, 20);
        insertar(ana, "https://t/a", "impresion", 2500, 4, 10);

        List<RecomendacionEventoRegistrado> eventos = feedback.obtenerRecomendacionEventos(100);

        assertThat(eventos).containsExactly(
                new RecomendacionEventoRegistrado(ana, "https://t/a", "impresion", 2500, 4, T0.plusSeconds(10)),
                new RecomendacionEventoRegistrado(beto, "https://t/b", "like", null, null, T0.plusSeconds(20)));
    }

    @Test
    void theLimitKeepsTheMostRecentEventsStillOldestFirst() {
        for (int i = 1; i <= 5; i++) insertar(ana, "https://t/" + i, "ver", null, null, i);

        List<RecomendacionEventoRegistrado> eventos = feedback.obtenerRecomendacionEventos(3);

        assertThat(eventos).extracting(RecomendacionEventoRegistrado::url)
                .containsExactly("https://t/3", "https://t/4", "https://t/5");
    }

    @Test
    void eventsWithTheSameInstantKeepInsertionOrder() {
        insertar(ana, "https://t/primero", "ver", null, null, 7);
        insertar(ana, "https://t/segundo", "like", null, null, 7);

        assertThat(feedback.obtenerRecomendacionEventos(10)).extracting(RecomendacionEventoRegistrado::url)
                .containsExactly("https://t/primero", "https://t/segundo");
    }
}

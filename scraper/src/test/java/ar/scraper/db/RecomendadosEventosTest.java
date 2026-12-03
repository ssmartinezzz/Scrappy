package ar.scraper.db;

import ar.scraper.api.ApiException;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.UsuarioDePrueba;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.web.RecomendadosController;
import ar.scraper.web.ScraperService;
import ar.scraper.web.dto.EventosRecomendadosRequest;
import ar.scraper.web.dto.EventosRecomendadosRequest.Evento;
import ar.scraper.web.support.SujetoDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@DisplayName("RecomendadosController — POST /recomendados/eventos")
class RecomendadosEventosTest extends PostgresTestBase {

    private static final String URL = "https://t/remera-a";
    private static final String TIPO = "impresion";
    private static final String COUNT = "SELECT count(*) FROM recomendacion_evento";

    private JdbcTemplate jdbc;
    private RecomendadosController controller;
    private UUID yo;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource());
        DatabaseService db = TestDatabaseServices.create(dataSource());
        yo = SujetoDePrueba.entrar(dataSource(), "ADMIN");
        controller = new RecomendadosController(mock(ScraperService.class), db.feedback(),
                new RecommendationService(), new ar.scraper.security.ActorResolver());
    }

    @AfterEach
    void limpiarContextoDeSeguridad() {
        SujetoDePrueba.salir();
    }

    private void enviar(Evento... eventos) {
        controller.recomendadosEventos(new EventosRecomendadosRequest(List.of(eventos)));
    }

    private long filas() {
        return jdbc.queryForObject(COUNT, Long.class);
    }

    private void assertRechazado(EventosRecomendadosRequest body) {
        assertThatThrownBy(() -> controller.recomendadosEventos(body))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.code()).isEqualTo("solicitud_invalida");
                });
        assertThat(filas()).isZero();
    }

    private void assertRechazado(Evento evento) {
        assertRechazado(new EventosRecomendadosRequest(List.of(evento)));
    }

    @Test
    void eventsPersistForTheCurrentUserWithTheirColumns() {
        enviar(new Evento(URL, TIPO, 1200, 3), new Evento("https://t/b", "like", null, null));

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT usuario_id, producto_url, tipo, dwell_ms, posicion, ocurrido_en FROM recomendacion_evento ORDER BY id");
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("usuario_id", yo).containsEntry("producto_url", URL)
                .containsEntry("tipo", TIPO).containsEntry("dwell_ms", 1200).containsEntry("posicion", 3);
        assertThat(rows.get(0).get("ocurrido_en")).isNotNull();
        assertThat(rows.get(1)).containsEntry("tipo", "like").containsEntry("dwell_ms", null).containsEntry("posicion", null);
    }

    @Test
    void eventsAreStoredOnlyForTheCaller() {
        UUID otro = UsuarioDePrueba.crear(dataSource(), "otro");

        enviar(new Evento(URL, "ver", null, null));

        assertThat(jdbc.queryForObject(COUNT + " WHERE usuario_id = ?", Long.class, yo)).isEqualTo(1);
        assertThat(jdbc.queryForObject(COUNT + " WHERE usuario_id = ?", Long.class, otro)).isZero();
    }

    @Test
    void everyKnownTypeIsAccepted() {
        for (String tipo : List.of("impresion", "detalle", "ver", "favorito", "like", "dislike")) {
            enviar(new Evento(URL, tipo, null, null));
        }

        assertThat(filas()).isEqualTo(6);
    }

    @Test
    void zeroDwellAndPositionAreAccepted() {
        enviar(new Evento(URL, TIPO, 0, 0));

        assertThat(filas()).isEqualTo(1);
    }

    @Test
    void aBatchOf200IsAcceptedAndOf201IsRejected() {
        List<Evento> doscientos = new ArrayList<>();
        for (int i = 0; i < 200; i++) doscientos.add(new Evento(URL + i, TIPO, i, i));

        controller.recomendadosEventos(new EventosRecomendadosRequest(doscientos));
        assertThat(filas()).isEqualTo(200);

        List<Evento> doscientosUno = new ArrayList<>(doscientos);
        doscientosUno.add(new Evento(URL, TIPO, null, null));
        assertThatThrownBy(() -> controller.recomendadosEventos(new EventosRecomendadosRequest(doscientosUno)))
                .isInstanceOf(ApiException.class);
        assertThat(filas()).isEqualTo(200);
    }

    @Test
    void aMissingListIsRejected() {
        assertRechazado(new EventosRecomendadosRequest(null));
    }

    @Test
    void anEmptyListIsRejected() {
        assertRechazado(new EventosRecomendadosRequest(List.of()));
    }

    @Test
    void aBlankUrlIsRejected() {
        assertRechazado(new Evento("  ", TIPO, null, null));
        assertRechazado(new Evento(null, TIPO, null, null));
    }

    @Test
    void aUrlLongerThanTheCapIsRejected() {
        String tope = "https://t/" + "a".repeat(EventosRecomendadosRequest.MAX_URL - 10);
        assertRechazado(new Evento(tope + "a", TIPO, null, null));
        enviar(new Evento(tope, TIPO, null, null));
        assertThat(filas()).isEqualTo(1);
    }

    @Test
    void anUnknownTypeIsRejected() {
        assertRechazado(new Evento(URL, "compra", null, null));
        assertRechazado(new Evento(URL, null, null, null));
    }

    @Test
    void aNegativeDwellIsRejected() {
        assertRechazado(new Evento(URL, TIPO, -1, null));
    }

    @Test
    void aNegativePositionIsRejected() {
        assertRechazado(new Evento(URL, TIPO, null, -1));
    }

    @Test
    void oneInvalidEventRejectsTheWholeBatchAndWritesNothing() {
        assertThatThrownBy(() -> enviar(new Evento(URL, TIPO, 10, 1), new Evento(URL, "compra", null, null)))
                .isInstanceOf(ApiException.class);

        assertThat(filas()).isZero();
    }
}

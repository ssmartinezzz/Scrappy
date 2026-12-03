package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.api.ApiException;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.RecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RecomendadosEvaluacionController — GET /ml/recomendados/evaluacion")
class RecomendadosEvaluacionControllerTest {

    private ScraperService service;
    private FeedbackPort feedback;
    private RecomendadosEvaluacionController controller;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        feedback = mock(FeedbackPort.class);
        controller = new RecomendadosEvaluacionController(service, feedback, new RecommendationService());
    }

    private static Product producto(String url) {
        return Product.builder()
                .sitio("TestSitio").nombre("Zapatilla " + url).precio(10000).url(url).imagenUrl("img")
                .categoria("Zapatilla").genero("hombre").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("Nike").rubro("indumentaria").gymrat(false).build();
    }

    private void catalogo(String... urls) {
        List<Product> productos = new ArrayList<>();
        for (String u : urls) productos.add(producto(u));
        when(service.getLastResult()).thenReturn(new AggregatedResult(
                productos, Map.of(), Map.of(), null, 0, 0, Map.of()));
    }

    @Test
    void answersWithBothRankersAndTheRequestedK() {
        catalogo("https://t/p1", "https://t/p5");
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            eventos.add(new RecomendacionEventoRegistrado(u, "https://t/p" + i, "like", null, null,
                    Instant.parse("2026-12-01T00:00:00Z").plusSeconds(i)));
        }
        when(feedback.obtenerRecomendacionEventos(anyInt())).thenReturn(eventos);

        var respuesta = controller.evaluacion(12);

        var data = respuesta.getBody().getData();
        assertThat(respuesta.getStatusCode().value()).isEqualTo(200);
        assertThat(data.k()).isEqualTo(12);
        assertThat(data.usuariosEvaluados()).isEqualTo(1);
        assertThat(data.rankers()).containsOnlyKeys("actual", "texto", "perfil", "multifuente");
        verify(feedback).obtenerRecomendacionEventos(RecomendadosEvaluacionController.EVENTOS_MAXIMOS);
    }

    @Test
    void withoutEventsEverythingIsZero() {
        catalogo("https://t/p1");
        when(feedback.obtenerRecomendacionEventos(anyInt())).thenReturn(List.of());

        var data = controller.evaluacion(24).getBody().getData();

        assertThat(data.usuariosEvaluados()).isZero();
        assertThat(data.usuariosOmitidos()).isZero();
    }

    @Test
    void theBoundsOfKAreInclusive() {
        catalogo("https://t/p1");
        when(feedback.obtenerRecomendacionEventos(anyInt())).thenReturn(List.of());

        assertThat(controller.evaluacion(RecomendadosEvaluacionController.K_MINIMO).getBody().getData().k()).isEqualTo(1);
        assertThat(controller.evaluacion(RecomendadosEvaluacionController.K_MAXIMO).getBody().getData().k()).isEqualTo(200);
    }

    @Test
    void kOutsideTheRangeIsABadRequest() {
        catalogo("https://t/p1");

        for (int k : new int[]{0, -1, 201, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            assertThatThrownBy(() -> controller.evaluacion(k))
                    .isInstanceOfSatisfying(ApiException.class, e -> {
                        assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                        assertThat(e.code()).isEqualTo("solicitud_invalida");
                    });
        }
    }

    @Test
    void withoutACatalogTheAnswerIsAConflict() {
        when(service.getLastResult()).thenReturn(null);

        assertThatThrownBy(() -> controller.evaluacion(24))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.code()).isEqualTo("catalogo_no_disponible");
                });
    }
}

package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.OutfitService;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.web.support.SujetoDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RecomendadosController — taste profile")
class RecomendadosPerfilTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");

    private ScraperService service;
    private FeedbackPort feedback;
    private RecomendadosController controller;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        feedback = mock(FeedbackPort.class);
        SujetoDePrueba.entrar("ADMIN");
        controller = new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                Clock.fixed(AHORA, ZoneOffset.UTC));
        when(feedback.obtenerOutfitFeedback(any())).thenReturn(List.of());
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of());
        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt())).thenReturn(List.of());
    }

    @AfterEach
    void limpiar() {
        SujetoDePrueba.salir();
    }

    private static Product producto(String url, String categoria, String marca, int scoreP) {
        return Product.builder()
                .sitio("TestSitio").nombre("Item " + url).precio(10000).url(url).imagenUrl("https://img/t.jpg")
                .categoria(categoria).genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca(marca).rubro("indumentaria").build();
    }

    private void catalogo(Product... productos) {
        when(service.getLastResult()).thenReturn(new AggregatedResult(
                List.of(productos), Map.of(), Map.of(), null, 0, 0, Map.of()));
    }

    private List<String> pedir() {
        return controller.recomendados(0, 24, null, null).getBody().getData().stream()
                .map(n -> n.get("url").asText()).toList();
    }

    private static RecomendacionEventoRegistrado ev(String url, String tipo) {
        return new RecomendacionEventoRegistrado(UUID.randomUUID(), url, tipo, null, null, AHORA);
    }

    @Test
    @DisplayName("without events the order is the base score order")
    void withoutEventsBaseOrder() {
        catalogo(producto("caro", "Buzo", "A", 90), producto("barato", "Remera", "B", 10));

        assertThat(pedir()).containsExactly("barato", "caro");
    }

    @Test
    @DisplayName("the user's events reorder the feed and are read through the clock-fixed profile")
    void eventsReorder() {
        catalogo(producto("liked", "Buzo", "A", 40), producto("otro", "Remera", "B", 30),
                producto("hermano", "Buzo", "A", 41));
        assertThat(pedir().get(0)).isEqualTo("otro");

        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt()))
                .thenReturn(List.of(ev("liked", "like")));

        assertThat(pedir().get(0)).isNotEqualTo("otro");
        verify(feedback, org.mockito.Mockito.atLeastOnce())
                .obtenerRecomendacionEventos(any(UUID.class), org.mockito.ArgumentMatchers.eq(500));
    }

    @Test
    @DisplayName("a disliked url leaves the feed but its brand and category bucket stays")
    void dislikeExcludesOnlyTheExactUrl() {
        catalogo(producto("vetado", "Buzo", "A", 40), producto("hermano", "Buzo", "A", 41),
                producto("otro", "Remera", "B", 42));
        when(feedback.obtenerOutfitFeedback(any()))
                .thenReturn(List.of(new OutfitItemRow("catalog", "vetado", false, "catalog")));

        assertThat(pedir()).containsExactlyInAnyOrder("hermano", "otro").doesNotContain("vetado");
    }

    @Test
    @DisplayName("the outfit like-count boost no longer applies on /recomendados")
    void likedRowsDoNotBoost() {
        catalogo(producto("a", "Buzo", "A", 50), producto("b", "Remera", "B", 60));
        when(feedback.obtenerOutfitFeedback(any()))
                .thenReturn(List.of(new OutfitItemRow("catalog", "b", true, "catalog")));

        assertThat(pedir()).containsExactly("a", "b");
    }

    @Test
    @DisplayName("a dismissed category stays out permanently")
    void categoryDismissStays() {
        catalogo(producto("zap", "Zapatilla", "A", 10), producto("buzo", "Buzo", "B", 50));
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of("Zapatilla"));
        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt()))
                .thenReturn(List.of(ev("zap", "like")));

        assertThat(pedir()).containsExactly("buzo");
    }

    @Test
    @DisplayName("outfit feedback models are untouched by the per-url builder")
    void outfitsModelUnchanged() {
        List<OutfitItemRow> filas = List.of(new OutfitItemRow("catalog", "vetado", false, "catalog"));
        List<Product> productos = List.of(producto("vetado", "Buzo", "A", 40));

        OutfitService.FeedbackModel outfits = ar.scraper.outfits.FeedbackModels.build(filas, productos, Set.of());
        OutfitService.FeedbackModel porUrl = ar.scraper.outfits.FeedbackModels.buildPorUrl(filas, Set.of());

        assertThat(outfits.exclude()).containsExactly("A|Buzo");
        assertThat(porUrl.exclude()).containsExactly("vetado");
        assertThat(porUrl.boostLikeCount()).isEmpty();
    }
}

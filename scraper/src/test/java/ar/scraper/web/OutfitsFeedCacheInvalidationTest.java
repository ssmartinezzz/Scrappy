package ar.scraper.web;

import ar.scraper.catalog.PoliticaStock;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.FeedReranker;
import ar.scraper.outfits.OutfitService;
import ar.scraper.outfits.SavedOutfitsPort;
import ar.scraper.web.support.SujetoDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("OutfitsController — invalidates the /recomendados feed cache")
class OutfitsFeedCacheInvalidationTest {

    private final Object catalogo = new Object();
    private FeedCache cache;
    private OutfitsController controller;
    private UUID usuario;

    @BeforeEach
    void setUp() {
        usuario = SujetoDePrueba.entrar("ADMIN");
        cache = new FeedCache(8);
        controller = new OutfitsController(mock(ScraperService.class), mock(FeedbackPort.class),
                mock(SavedOutfitsPort.class), mock(OutfitService.class), new ar.scraper.security.ActorResolver(),
                PoliticaStock.porDefecto(), cache);
    }

    @AfterEach
    void limpiar() {
        SujetoDePrueba.salir();
    }

    private void guardarEntrada(UUID dueno) {
        var clave = new FeedCache.Clave(dueno, 1L, 1, 1, "", "");
        cache.guardar(clave, catalogo, new FeedCache.Entrada(new FeedReranker.Ranking(List.of(), 0), 0, 0),
                cache.marca());
    }

    @Test
    @DisplayName("saving outfit feedback drops only that user's cached feed")
    void feedbackInvalidates() {
        guardarEntrada(usuario);
        guardarEntrada(UUID.randomUUID());

        controller.outfitFeedback(Map.of("genero", "hombre", "items",
                List.of(Map.of("slot", "top", "url", "u", "liked", false))));

        assertThat(cache.tamanio()).isEqualTo(1);
    }

    @Test
    @DisplayName("resetting outfit feedback drops the user's cached feed")
    void resetInvalidates() {
        guardarEntrada(usuario);

        controller.resetOutfitFeedback("gym");

        assertThat(cache.tamanio()).isZero();
    }
}

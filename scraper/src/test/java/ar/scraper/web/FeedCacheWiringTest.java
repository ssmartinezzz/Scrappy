package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.CatalogoActualizado;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.model.Product;
import ar.scraper.outfits.TextSimilarityIndexProvider;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.OutfitService;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.outfits.SavedOutfitsPort;
import ar.scraper.security.ActorResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("FeedCache — Spring wiring")
class FeedCacheWiringTest {

    @Configuration
    @Import({TextSimilarityConfig.class, RecomendadosController.class, OutfitsController.class})
    static class Ctx {
        @Bean ScraperService service() { return mock(ScraperService.class); }
        @Bean FeedbackPort feedback() { return mock(FeedbackPort.class); }
        @Bean SavedOutfitsPort guardados() { return mock(SavedOutfitsPort.class); }
        @Bean OutfitService outfits() { return mock(OutfitService.class); }
        @Bean ActorResolver actor() { return new ActorResolver(); }
        @Bean PoliticaStock politica() { return PoliticaStock.porDefecto(); }
        @Bean RecommendationService recomendacion() { return new RecommendationService(); }
        @Bean ImageEmbeddingIndexProvider indices() { return ImageEmbeddingIndexProvider.vacio(); }
    }

    @Test
    @DisplayName("both controllers are built by the container around the one shared FeedCache bean")
    void sharedBean() {
        try (var contexto = new AnnotationConfigApplicationContext(Ctx.class)) {
            assertThat(contexto.getBeansOfType(FeedCache.class)).hasSize(1);
            assertThat(contexto.getBean(FeedCache.class).habilitada()).isTrue();
            assertThat(contexto.getBean(RecomendadosController.class)).isNotNull();
            assertThat(contexto.getBean(OutfitsController.class)).isNotNull();
        }
    }

    @Test
    @DisplayName("publishing CatalogoActualizado makes the container's listener build the text index without a request")
    void eventReachesTheListener() throws Exception {
        try (var contexto = new AnnotationConfigApplicationContext(Ctx.class)) {
            var productos = List.of(Product.builder().sitio("S").nombre("Remera lino").precio(1).url("https://t/1")
                    .categoria("Remera").talles(List.of()).build());
            when(contexto.getBean(ScraperService.class).getLastResult()).thenReturn(new AggregatedResult(productos,
                    Map.of(), Map.of(), null, 0, 0, Map.of()));
            var textos = contexto.getBean(TextSimilarityIndexProvider.class);

            contexto.publishEvent(new CatalogoActualizado(1));

            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (textos.actual(productos).tamanio() == 0 && System.nanoTime() < limite) Thread.sleep(10);
            assertThat(textos.actual(productos).tamanio()).isEqualTo(1);
        }
    }
}

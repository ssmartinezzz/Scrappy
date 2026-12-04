package ar.scraper.web;

import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.TextSimilarityIndexProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TextSimilarityConfig {

    @Bean
    TextSimilarityIndexProvider textSimilarityIndexProvider() {
        return new TextSimilarityIndexProvider();
    }

    @Bean
    FeedCache feedCache() {
        return new FeedCache(FeedCache.CAPACIDAD_POR_DEFECTO);
    }
}

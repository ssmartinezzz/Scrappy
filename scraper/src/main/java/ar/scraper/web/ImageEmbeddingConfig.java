package ar.scraper.web;

import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.ImageEmbeddingPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ImageEmbeddingConfig {

    @Bean
    ImageEmbeddingIndexProvider imageEmbeddingIndexProvider(ImageEmbeddingPort puerto, ScraperService service) {
        return new ImageEmbeddingIndexProvider(puerto, service::getLastResult);
    }
}

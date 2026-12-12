package ar.scraper.config;

import ar.scraper.catalog.RutaDeSegmento;
import ar.scraper.segmento.SegmentoResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class SegmentoConfig {

    @Bean
    RutaDeSegmento rutaDeSegmento() {
        SegmentoResolver resolver = SegmentoResolver.porDefecto();
        return p -> resolver.resolver(p).map(SegmentoResolver.Hoja::ruta).orElse(List.of());
    }
}

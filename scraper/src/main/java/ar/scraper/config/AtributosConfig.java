package ar.scraper.config;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class AtributosConfig {

    @Bean
    ExtractorDeAtributosTecnologia extractorDeAtributosTecnologia() {
        return new ExtractorDeAtributosTecnologia();
    }

    @Bean
    RegistroDeExtractoresDeAtributos registroDeExtractoresDeAtributos(List<ExtractorDeAtributos> extractores) {
        return new RegistroDeExtractoresDeAtributos(extractores);
    }
}

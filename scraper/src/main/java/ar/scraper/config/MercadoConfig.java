package ar.scraper.config;

import ar.scraper.indices.IndiceService;
import ar.scraper.mercado.MercadoPort;
import ar.scraper.mercado.MercadoRefreshJob;
import ar.scraper.mercado.MercadoService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
class MercadoConfig {

    private static final Duration SILENCIO_ANTES_DE_REFRESCAR = Duration.ofSeconds(30);

    @Bean
    MercadoService mercadoService(MercadoPort mercadoPort, IndiceService indiceService) {
        return new MercadoService(mercadoPort, indiceService);
    }

    @Bean
    MercadoRefreshJob mercadoRefreshJob(MercadoService mercadoService) {
        return new MercadoRefreshJob(mercadoService, SILENCIO_ANTES_DE_REFRESCAR);
    }
}

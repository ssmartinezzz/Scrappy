package ar.scraper.config;

import ar.scraper.catalog.CatalogoActualizado;
import ar.scraper.mercado.MercadoRefreshJob;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class MercadoRefreshListener {

    private final MercadoRefreshJob job;

    @EventListener(ApplicationReadyEvent.class)
    void alEstarListo() {
        job.alArrancar();
    }

    @EventListener(CatalogoActualizado.class)
    void alCambiarElCatalogo() {
        job.alCambiarElCatalogo();
    }
}

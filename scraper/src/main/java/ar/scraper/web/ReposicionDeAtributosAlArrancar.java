package ar.scraper.web;

import ar.scraper.catalog.ReposicionDeAtributos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class ReposicionDeAtributosAlArrancar {

    private static final Logger LOG = LoggerFactory.getLogger(ReposicionDeAtributosAlArrancar.class);

    private final ReposicionDeAtributos reposicion;
    private final ScraperService service;

    ReposicionDeAtributosAlArrancar(ReposicionDeAtributos reposicion, ScraperService service) {
        this.reposicion = reposicion;
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alArrancar() {
        try {
            if (reposicion.reponer() > 0) service.recargarCatalogo();
        } catch (Exception e) {
            LOG.error("[ATRIBUTOS] No se pudieron reponer los atributos faltantes: {}", e.getMessage(), e);
        }
    }
}

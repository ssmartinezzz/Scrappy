package ar.scraper.web;

import ar.scraper.tipoproducto.ReposicionDeTipos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class ReposicionDeTiposAlArrancar {

    private static final Logger LOG = LoggerFactory.getLogger(ReposicionDeTiposAlArrancar.class);

    private final ReposicionDeTipos reposicion;
    private final ScraperService service;

    ReposicionDeTiposAlArrancar(ReposicionDeTipos reposicion, ScraperService service) {
        this.reposicion = reposicion;
        this.service = service;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alArrancar() {
        try {
            if (reposicion.reponer() > 0) service.recargarCatalogo();
        } catch (Exception e) {
            LOG.error("[TIPOS] No se pudo reponer el tipo de los productos: {}", e.getMessage(), e);
        }
    }
}

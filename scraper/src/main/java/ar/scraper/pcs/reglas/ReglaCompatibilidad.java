package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.pcs.TechSpecs;

public interface ReglaCompatibilidad {

    boolean permite(TechSpecs candidato, ContextoDeArmado contexto);

    String motivo();
}

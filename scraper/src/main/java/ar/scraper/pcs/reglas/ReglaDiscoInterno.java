package ar.scraper.pcs.reglas;

import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.pcs.ContextoDeArmado;

public class ReglaDiscoInterno implements ReglaCompatibilidad {

    @Override
    public boolean permite(TechSpecs candidato, ContextoDeArmado contexto) {
        return candidato.tipoAlmacenamiento().esConocido();
    }

    @Override
    public String motivo() {
        return "no es un disco interno";
    }
}

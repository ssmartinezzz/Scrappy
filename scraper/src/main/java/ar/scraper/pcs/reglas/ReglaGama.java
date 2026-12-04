package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public class ReglaGama implements ReglaCompatibilidad {

    @Override
    public boolean permite(TechSpecs candidato, ContextoDeArmado contexto) {
        Gama pedida = contexto.gamaPedida();
        if (pedida == null) return true;
        return candidato.gama() == pedida;
    }

    @Override
    public String motivo() {
        return "ningún candidato alcanza la gama pedida";
    }
}

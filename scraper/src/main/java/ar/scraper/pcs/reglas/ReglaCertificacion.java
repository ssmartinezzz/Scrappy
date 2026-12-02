package ar.scraper.pcs.reglas;

import ar.scraper.pcs.Certificacion;
import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.pcs.TechSpecs;

public class ReglaCertificacion implements ReglaCompatibilidad {

    @Override
    public boolean permite(TechSpecs candidato, ContextoDeArmado contexto) {
        if (candidato.certificacion() == Certificacion.NINGUNA) return true;
        return candidato.certificacion().alcanza(contexto.certificacionMinima());
    }

    @Override
    public String motivo() {
        return "la fuente no alcanza la certificación mínima requerida";
    }
}

package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ReglaRamMinimaGb implements ReglaCompatibilidad {

    private final Integer pedido;

    @Override
    public boolean permite(TechSpecs candidato, ContextoDeArmado contexto) {
        if (pedido == null) return true;
        return candidato.capacidadGb() >= pedido;
    }

    @Override
    public String motivo() {
        return "no llega a los " + pedido + " GB de RAM pedidos";
    }
}

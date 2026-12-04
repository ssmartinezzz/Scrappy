package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ReglaTipoCoolerPedido implements ReglaCompatibilidad {

    private final TipoCooler pedido;

    @Override
    public boolean permite(TechSpecs candidato, ContextoDeArmado contexto) {
        if (pedido == null) return true;
        return candidato.tipoCooler() == pedido;
    }

    @Override
    public String motivo() {
        return "no es refrigeración " + pedido + ", la pedida";
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosTelevisor;

import java.util.function.Consumer;

public final class RasgosTelevisor implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosTelevisor a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.TELEVISOR_PULGADAS, a.pulgadas(), rasgos);
    }
}

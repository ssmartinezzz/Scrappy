package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosPintura;

import java.util.function.Consumer;

public final class RasgosPintura implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosPintura a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.PINTURA_LITROS, a.litros(), rasgos);
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosHeladera;

import java.util.function.Consumer;

public final class RasgosHeladera implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosHeladera a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.HELADERA_LITROS, a.litros(), rasgos);
    }
}

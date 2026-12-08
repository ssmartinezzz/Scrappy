package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosColchon;

import java.util.function.Consumer;

public final class RasgosColchon implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosColchon a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.COLCHON_ANCHO, a.anchoCm(), rasgos);
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCalzado;

import java.util.function.Consumer;

public final class RasgosCalzado implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosCalzado a)) return;
        RasgosTipados.categorico(RasgosTipados.categoria(p), "modelo", a.modelo(), rasgos);
    }
}

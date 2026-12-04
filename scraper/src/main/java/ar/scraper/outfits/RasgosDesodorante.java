package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosDesodorante;

import java.util.function.Consumer;

public final class RasgosDesodorante implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosDesodorante a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.DESODORANTE_ML, a.volumenMl(), rasgos);
    }
}

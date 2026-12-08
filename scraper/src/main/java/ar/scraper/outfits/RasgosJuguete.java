package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosJuguete;

import java.util.function.Consumer;

public final class RasgosJuguete implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosJuguete a)) return;
        RasgosTipados.categorico(RasgosTipados.categoria(p), "franquicia", a.franquicia(), rasgos);
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.function.Consumer;

public interface ExtractorDeRasgos {

    void agregar(Product p, Consumer<String> rasgos);
}

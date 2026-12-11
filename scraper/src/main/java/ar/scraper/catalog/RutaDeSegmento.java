package ar.scraper.catalog;

import ar.scraper.model.Product;

import java.util.List;

@FunctionalInterface
public interface RutaDeSegmento {

    RutaDeSegmento NINGUNA = p -> List.of();

    List<String> de(Product p);
}

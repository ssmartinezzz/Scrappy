package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;

import java.util.Set;

public interface ExtractorDeAtributos {

    Set<String> categorias();

    Atributos extraer(Product p);
}

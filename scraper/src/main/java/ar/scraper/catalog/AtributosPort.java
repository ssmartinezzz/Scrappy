package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;

import java.util.List;

public interface AtributosPort {

    record AtributosDeProducto(String url, Atributos atributos) {
    }

    int guardar(List<AtributosDeProducto> atributos);

    List<Product> productosSinAtributos(int limite);
}

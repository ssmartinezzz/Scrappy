package ar.scraper.atributos;

import ar.scraper.model.Product;

import java.util.List;

public final class SuplementosConAtributos {

    private static final ExtractorDeAtributosSuplemento EXTRACTOR = new ExtractorDeAtributosSuplemento();

    private SuplementosConAtributos() {
    }

    public static Product de(Product producto) {
        return producto.toBuilder().atributos(EXTRACTOR.extraer(producto)).build();
    }

    public static List<Product> de(List<Product> productos) {
        return productos.stream().map(SuplementosConAtributos::de).toList();
    }
}

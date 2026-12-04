package ar.scraper.pcs;

import ar.scraper.model.Product;

import java.util.List;

public final class ProductosConAtributos {

    private static final ExtractorDeAtributosTecnologia EXTRACTOR = new ExtractorDeAtributosTecnologia();

    private ProductosConAtributos() {
    }

    public static Product de(Product producto) {
        return producto.toBuilder().atributos(EXTRACTOR.extraer(producto)).build();
    }

    public static List<Product> de(List<Product> productos) {
        return productos.stream().map(ProductosConAtributos::de).toList();
    }
}

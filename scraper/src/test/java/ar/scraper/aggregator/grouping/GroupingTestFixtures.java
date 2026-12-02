package ar.scraper.aggregator.grouping;

import ar.scraper.model.Product;

import java.util.List;

final class GroupingTestFixtures {

    private GroupingTestFixtures() {}

    static Product product(String sitio, String nombre, String marca, String categoria, double precio) {
        return Product.builder()
                .sitio(sitio)
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://example.com/" + nombre)
                .imagenUrl("")
                .categoria(categoria)
                .genero("")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .build();
    }
}

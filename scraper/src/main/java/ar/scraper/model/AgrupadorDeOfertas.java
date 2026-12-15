package ar.scraper.model;

import java.util.List;

public interface AgrupadorDeOfertas {

    AgrupadorDeOfertas NINGUNO = productos -> new Reparto(List.of(), productos);

    Reparto repartir(List<Product> productos);

    default List<List<Product>> reunir(List<List<Product>> gruposPorNombre) {
        return gruposPorNombre;
    }

    record Reparto(List<List<Product>> porTipo, List<Product> sinTipo) {
    }
}

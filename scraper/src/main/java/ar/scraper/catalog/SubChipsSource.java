package ar.scraper.catalog;

import java.util.List;
import java.util.Map;

public interface SubChipsSource {

    record SubChip(String valor, String etiqueta) {}

    Map<String, List<SubChip>> porCategoria();

    static SubChipsSource vacio() {
        return Map::of;
    }
}

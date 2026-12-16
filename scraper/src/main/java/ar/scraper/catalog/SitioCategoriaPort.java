package ar.scraper.catalog;

import ar.scraper.model.SitioCategoriaNodo;

import java.util.List;
import java.util.Map;

public interface SitioCategoriaPort {

    int upsertArbol(String sitio, List<SitioCategoriaNodo> arbol);

    Map<Integer, String> categoriaPorOrigen(String sitio);

    default Map<Integer, String> subCategoriaPorOrigen(String sitio) {
        return Map.of();
    }

    default Map<Integer, String> rutaPorOrigen(String sitio) {
        return Map.of();
    }
}

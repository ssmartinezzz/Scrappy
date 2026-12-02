package ar.scraper.catalog;

import java.time.Instant;
import java.util.Optional;

public interface CatalogQueryPort {

    CatalogPage buscar(CatalogFilter filtro, String orden, int page, int size);

    CatalogPage buscar(CatalogFilter filtro, String orden, int page, int size,
                       Optional<Instant> desde);

    CatalogKeysetPage buscarPorCursor(CatalogFilter filtro, String orden, CatalogCursor cursor, int size,
                                      Optional<Instant> desde);

    Facets facetas();

    Facets facetas(Optional<Instant> desde);

    CatalogResumen resumen();

    CatalogResumen resumen(Optional<Instant> desde);
}

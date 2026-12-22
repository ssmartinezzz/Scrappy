package ar.scraper.catalog;

import java.util.List;

public record CategoriaFaceta(String categoria, String rubro, long n, List<SubCategoriaFaceta> subs) {
}

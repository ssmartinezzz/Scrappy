package ar.scraper.catalog;

import ar.scraper.model.Product;

import java.util.List;

public record CatalogKeysetPage(List<Product> productos, CatalogCursor siguiente) {
}

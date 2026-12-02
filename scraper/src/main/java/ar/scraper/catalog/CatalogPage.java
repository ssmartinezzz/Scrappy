package ar.scraper.catalog;

import ar.scraper.model.Product;

import java.util.List;

public record CatalogPage(List<Product> productos, int total) {
}

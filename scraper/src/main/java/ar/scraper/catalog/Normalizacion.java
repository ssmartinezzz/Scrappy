package ar.scraper.catalog;

import java.util.List;

public record Normalizacion(String url, String categoria, String marca, String genero,
                            List<String> talles, String subCategoria, String rubro) {}

package ar.scraper.promos;

@FunctionalInterface
public interface PaginaWeb {
    String html(String url);
}

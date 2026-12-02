package ar.scraper.model.promo;

public enum Alcance {
    SITIO("sitio"),
    PRODUCTO("producto");

    private final String sql;

    Alcance(String sql) { this.sql = sql; }

    public String sql() { return sql; }
}

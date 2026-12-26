package ar.scraper.db.migration;

import ar.scraper.classification.BrandExtractor;
import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V182 — Blinktrash seed, toy brands, Model Kit, and a contained rollback")
class V182SeedBlinktrashTest extends PostgresTestBase {

    @Test
    @DisplayName("Blinktrash is seeded as a multi-brand Tiendanube toy store")
    void seedsBlinktrash() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT nombre, plataforma, monomarca, rubro_por_defecto FROM sitio WHERE sitio_key = 'blinktrash'")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString("nombre")).isEqualTo("Blinktrash");
            assertThat(rs.getString("plataforma")).isEqualTo("tiendanube");
            assertThat(rs.getBoolean("monomarca")).isFalse();
            assertThat(rs.getString("rubro_por_defecto")).isEqualTo("juguetes");
        }
    }

    @Test
    @DisplayName("Every toy brand the extractor can return has its marca row")
    void everyToyBrandHasARow() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            for (String marca : BrandExtractor.MARCAS_DE_JUGUETES) {
                assertThat(count(st, "SELECT count(*) FROM marca WHERE nombre = '" + marca + "'")).as(marca).isEqualTo(1);
            }
        }
    }

    @Test
    @DisplayName("Rolling back removes the site, its brands and Model Kit, and clears them from products")
    void rollbackIsContained() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                int sitiosAntes = count(st, "SELECT count(*) FROM sitio");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria, marca) VALUES "
                        + "('https://v182.test/kit', 'Hadriatica', 'Model Kit Gundam', 1000, 'juguetes', 'Figura Coleccionable', 'Model Kit', 'Playmobil')");

                st.execute(DocumentedRollback.sqlFor("V182"));

                assertThat(count(st, "SELECT count(*) FROM sitio WHERE sitio_key = 'blinktrash'")).isZero();
                assertThat(count(st, "SELECT count(*) FROM sitio")).isEqualTo(sitiosAntes - 1);
                assertThat(count(st, "SELECT count(*) FROM marca WHERE nombre IN ('Playmobil', 'Konami')")).isZero();
                assertThat(count(st, "SELECT count(*) FROM marca WHERE nombre = 'Mattel'")).isEqualTo(1);
                assertThat(count(st, "SELECT count(*) FROM sub_categoria WHERE nombre = 'Model Kit'")).isZero();
                assertThat(count(st, "SELECT count(*) FROM productos WHERE url = 'https://v182.test/kit' AND marca IS NULL AND sub_categoria IS NULL")).isEqualTo(1);
            } finally {
                c.rollback();
            }
        }
    }

    private static int count(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}

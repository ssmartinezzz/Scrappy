package ar.scraper.db;

import ar.scraper.catalog.Normalizacion;
import ar.scraper.catalog.ProductPort;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProductPort.compactarTrasEscrituraMasiva — VACUUM (ANALYZE) productos outside any transaction")
class CompactarTrasEscrituraMasivaTest extends PostgresTestBase {

    private static final String URL = "https://t/vacuum-a";

    private ProductPort productos;

    @BeforeEach
    void setUp() {
        TestDatabaseServices.create(dataSource()).upsertProductos(List.of(Product.builder()
                .sitio("freres").nombre("Producto").precio(15000.0).url(URL)
                .imagenUrl("http://img.example/x.jpg").categoria("Remera").genero("hombre")
                .talles(List.of("M")).ml(Product.MlScore.EMPTY).marca("Nike").rubro("indumentaria")
                .gymrat(false).marcaPremium(false).senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY).build()));
        productos = TestDatabaseServices.productos(dataSource());
    }

    private long vacuumCount() throws Exception {
        try (Connection c = dataSource().getConnection();
             var ps = c.prepareStatement("SELECT vacuum_count + analyze_count FROM pg_stat_user_tables "
                     + "WHERE relname = 'productos'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private long awaitAbove(long before) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        long now = vacuumCount();
        while (now <= before && System.currentTimeMillis() < deadline) {
            Thread.sleep(200);
            now = vacuumCount();
        }
        return now;
    }

    @Test
    @DisplayName("it runs after a batch write and the table's vacuum and analyze counters advance")
    void vacuumsTheTable() throws Exception {
        productos.actualizarNormalizaciones(List.of(new Normalizacion(URL, "Remera", "Adidas", "hombre",
                null, "", "indumentaria", null)));
        long before = vacuumCount();

        productos.compactarTrasEscrituraMasiva();

        assertThat(awaitAbove(before)).isGreaterThan(before);
    }
}

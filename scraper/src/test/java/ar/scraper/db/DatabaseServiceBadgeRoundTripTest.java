package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Badge taxonomy")
@Story("Multi-value ml_badge join/split round-trip")
@DisplayName("DatabaseService — multi-value ml_badge join/split round-trip")
class DatabaseServiceBadgeRoundTripTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product productoConBadges(String url, List<String> badges) {
        Product.MlScore ml = new Product.MlScore(
                80, badges, true, "estable", 20, 0.5, "standard");
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto multi-badge")
                .precio(15000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(ml)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }

    @Test
    void upsertAndCargarProductosRoundTripsMultiValueBadges() {
        Product p = productoConBadges("https://site.com/multi", List.of("verified_deal", "trending"));

        db.upsertProductos(List.of(p));
        List<Product> cargados = db.cargarProductos();

        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).ml().badges()).containsExactly("verified_deal", "trending");
        assertThat(cargados.get(0).ml().badge()).isEqualTo("verified_deal");
    }

    @Test
    void upsertAndCargarProductosRoundTripsSingleBadge() {
        Product p = productoConBadges("https://site.com/single-badge", List.of("all_time_low"));

        db.upsertProductos(List.of(p));
        List<Product> cargados = db.cargarProductos();

        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).ml().badges()).containsExactly("all_time_low");
    }

    @Test
    void upsertAndCargarProductosRoundTripsNoBadges() {
        Product p = productoConBadges("https://site.com/no-badge", List.of());

        db.upsertProductos(List.of(p));
        List<Product> cargados = db.cargarProductos();

        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).ml().badges()).isEmpty();
        assertThat(cargados.get(0).ml().badge()).isEmpty();
    }
}

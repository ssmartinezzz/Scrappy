package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogPage;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Catalog")
@Feature("Site registry")
@Story("marcaPremium is resolved in-memory from SiteRegistry, not a column or a join")
@DisplayName("ProductRowMapper — marcaPremium via SiteRegistry (real Postgres)")
class CatalogoMarcaPremiumViaSiteRegistryTest extends PostgresTestBase {

    @Test
    @DisplayName("un producto de un sitio premium (Harvey) sale con marcaPremium=true")
    void premiumSiteProductComesBackMarcaPremiumTrue() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        CatalogQueryRepository repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(producto("https://catalogo-premium.test/a", "Harvey")));

        CatalogPage page = repo.buscar(CatalogFilter.todo(), "precio_asc", 1, 24);

        Product leido = page.productos().stream()
                .filter(p -> "https://catalogo-premium.test/a".equals(p.url()))
                .findFirst().orElseThrow();
        assertThat(leido.marcaPremium()).isTrue();
    }

    @Test
    @DisplayName("un producto de un sitio no premium (Freres) sale con marcaPremium=false")
    void nonPremiumSiteProductComesBackMarcaPremiumFalse() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        CatalogQueryRepository repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(producto("https://catalogo-premium.test/b", "Freres")));

        CatalogPage page = repo.buscar(CatalogFilter.todo(), "precio_asc", 1, 24);

        Product leido = page.productos().stream()
                .filter(p -> "https://catalogo-premium.test/b".equals(p.url()))
                .findFirst().orElseThrow();
        assertThat(leido.marcaPremium()).isFalse();
    }

    @Test
    @DisplayName("un sitio desconocido (no sembrado en sitio) abstiene a marcaPremium=false")
    void unknownSiteAbstainsToMarcaPremiumFalse() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        CatalogQueryRepository repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(producto("https://catalogo-premium.test/c", "SitioNuncaVisto")));

        CatalogPage page = repo.buscar(CatalogFilter.todo(), "precio_asc", 1, 24);

        Product leido = page.productos().stream()
                .filter(p -> "https://catalogo-premium.test/c".equals(p.url()))
                .findFirst().orElseThrow();
        assertThat(leido.marcaPremium()).isFalse();
    }

    private static Product producto(String url, String sitio) {
        return Product.builder()
                .sitio(sitio)
                .nombre("Producto de prueba")
                .precio(10000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("img")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }
}

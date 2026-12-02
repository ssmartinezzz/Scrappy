package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogPage;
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
@Feature("Catalog query")
@Story("Ordering, with the two in-memory bugs fixed")
@DisplayName("/api/data — orden por SQL")
class CatalogOrdenTest extends PostgresTestBase {

    private DatabaseService db;
    private CatalogQueryRepository repo;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(
                producto("https://s.com/barato", 100, 30, null),
                producto("https://s.com/caro", 9000, 90, null),
                producto("https://s.com/medio", 500, 60, 1000.0),
                producto("https://s.com/oferton", 700, 45, 2800.0)
        ));
    }

    @Test
    @DisplayName("ML Score devuelve el MEJOR score primero, no el peor")
    void mlScoreOrdenaDescendente() {
        List<String> urls = urls("composite");

        assertThat(urls).startsWith("https://s.com/caro");
        assertThat(urls).endsWith("https://s.com/barato");
    }

    @Test
    @DisplayName("% Oferta ordena por descuento pero NO descarta lo que no tiene")
    void ofertaOrdenaSinFiltrar() {
        CatalogPage p = repo.buscar(CatalogFilter.todo(), "desc_pct", 1, 50);

        assertThat(p.productos().stream().map(Product::url).toList())
                .startsWith("https://s.com/oferton", "https://s.com/medio");
        assertThat(p.total())
                .as("cambiar el orden no puede cambiar cuántos productos hay")
                .isEqualTo(4);
    }

    @Test
    @DisplayName("desc_pct: un descuento negativo conocido queda ANTES que un precio_orig NULL, no empatado con él en 0%")
    void unDescuentoNegativoConocidoVaAntesQueUnPrecioOrigNulo() {
        db.upsertProductos(List.of(
                producto("https://s.com/barato", 100, 30, null),
                producto("https://s.com/caro", 9000, 90, null),
                producto("https://s.com/medio", 500, 60, 1000.0),
                producto("https://s.com/oferton", 700, 45, 2800.0),
                producto("https://s.com/precio-subio", 500, 50, 400.0)
        ));

        List<String> urls = urls("desc_pct");
        int idxNegativo = urls.indexOf("https://s.com/precio-subio");
        int idxBarato = urls.indexOf("https://s.com/barato");
        int idxCaro = urls.indexOf("https://s.com/caro");

        assertThat(idxNegativo).as("precio-subio (-25%%, conocido)").isGreaterThanOrEqualTo(0);
        assertThat(idxNegativo)
                .as("un descuento negativo CONOCIDO va antes que precio_orig NULL")
                .isLessThan(idxBarato)
                .isLessThan(idxCaro);
        assertThat(urls.indexOf("https://s.com/oferton"))
                .as("los descuentos positivos genuinos siguen primero")
                .isLessThan(idxNegativo);
        assertThat(urls.indexOf("https://s.com/medio")).isLessThan(idxNegativo);
    }

    @Test
    @DisplayName("El total no depende del orden elegido")
    void elTotalEsIndependienteDelOrden() {
        for (String orden : List.of("precio_asc", "precio_desc", "nombre_asc", "composite", "desc_pct")) {
            assertThat(repo.buscar(CatalogFilter.todo(), orden, 1, 50).total())
                    .as("total con orden=%s", orden)
                    .isEqualTo(4);
        }
    }

    @Test
    @DisplayName("Precio ascendente y descendente son inversos")
    void precioAscYDesc() {
        assertThat(urls("precio_asc")).containsExactly(
                "https://s.com/barato", "https://s.com/medio", "https://s.com/oferton", "https://s.com/caro");
        assertThat(urls("precio_desc")).containsExactly(
                "https://s.com/caro", "https://s.com/oferton", "https://s.com/medio", "https://s.com/barato");
    }

    private List<String> urls(String orden) {
        return repo.buscar(CatalogFilter.todo(), orden, 1, 50)
                .productos().stream().map(Product::url).toList();
    }

    private Product producto(String url, double precio, int score, Double precioOrig) {
        Product.MlScore ml = new Product.MlScore(score, List.of(), false, "estable", score, 0.0, "standard");
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto " + url)
                .precio(precio)
                .precioOriginal(precioOrig)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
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
}

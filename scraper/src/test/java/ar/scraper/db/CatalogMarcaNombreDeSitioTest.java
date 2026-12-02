package ar.scraper.db;

import ar.scraper.classification.BrandExtractor;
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
@Feature("Brand")
@Story("A store name is never a brand, and never offered as one")
@DisplayName("marca — un nombre de tienda no es una marca (D5)")
class CatalogMarcaNombreDeSitioTest extends PostgresTestBase {

    private CatalogQueryRepository repo;

    @BeforeEach
    void setUp() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(
                producto("http://midway.test/remera", "Remera Lisa Algodón", "Midway",
                        new BrandExtractor().extraer("Remera Lisa Algodón", "Midway")),
                producto("http://midway.test/nike", "Remera Nike Dri-Fit", "Midway",
                        new BrandExtractor().extraer("Remera Nike Dri-Fit", "Midway"))));
    }

    @Test
    @DisplayName("BrandExtractor abstiene con '' en vez de devolver el sitio")
    void extractorAbstiene() {
        BrandExtractor extractor = new BrandExtractor();

        assertThat(extractor.extraer("Remera Lisa Algodón", "Midway"))
                .as("sin marca curada en el nombre, el sitio NO es la respuesta")
                .isEmpty();
        assertThat(extractor.extraer("Remera Nike Dri-Fit", "Midway"))
                .as("una marca curada en el nombre sí gana")
                .isEqualTo("Nike");
    }

    @Test
    @DisplayName("?marca=Midway no devuelve nada: esa marca nunca existió")
    void filtrarPorNombreDeSitioNoDevuelveNada() {
        CatalogPage pagina = repo.buscar(
                CatalogFilter.todo().conMarcas(List.of("Midway")), "precio", 1, 50);

        assertThat(pagina.productos())
                .as("un filtro guardado con un nombre de tienda queda vacío, no cae de vuelta al sitio")
                .isEmpty();
    }

    @Test
    @DisplayName("Las facetas no ofrecen 'Midway' como marca, y sí ofrecen Nike")
    void facetasNoOfrecenElNombreDeSitio() {
        var marcas = repo.facetas().marcas();

        assertThat(marcas)
                .as("si la UI nunca la ofrece, el único modo de llegar al filtro vacío es un link viejo")
                .doesNotContainKey("Midway");
        assertThat(marcas).containsKey("Nike");
    }

    @Test
    @DisplayName("Fuark NO es el ejemplo: es sitio y marca curada a la vez")
    void fuarkSigueSiendoUnaMarcaValida() {
        assertThat(new BrandExtractor().extraer("Buzo Fuark Oversize", "Fuark"))
                .as("V19 protege Bulks/Fuark/Harvey justamente porque están en MARCAS")
                .isEqualTo("Fuark");
    }

    private Product producto(String url, String nombre, String sitio, String marca) {
        Product.MlScore ml = new Product.MlScore(70, List.of(), false, "estable", 50, 0.0, "standard");
        return Product.builder()
                .sitio(sitio)
                .nombre(nombre)
                .precio(10000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(ml)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }
}

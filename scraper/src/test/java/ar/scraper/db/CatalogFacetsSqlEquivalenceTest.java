package ar.scraper.db;

import ar.scraper.aggregator.FacetCalculator;
import ar.scraper.catalog.CatalogResumen;
import ar.scraper.catalog.Facets;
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
@Story("SQL facets match the in-memory ones")
@DisplayName("/api/facets — GROUP BY equivalente al barrido en memoria")
class CatalogFacetsSqlEquivalenceTest extends PostgresTestBase {

    private CatalogQueryRepository repo;
    private Facets enMemoria;
    private Facets enSql;

    @BeforeEach
    void setUp() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        List<Product> dataset = dataset();
        db.upsertProductos(dataset);

        enMemoria = FacetCalculator.calcular(dataset);
        enSql = repo.facetas();
    }

    @Test
    @DisplayName("Talles: mismas claves, mismos conteos y el mismo orden no alfabético")
    void talles() {
        assertThat(enSql.talles()).containsExactlyEntriesOf(enMemoria.talles());
    }

    @Test
    @DisplayName("Badges: un producto cuenta una vez POR BADGE")
    void badges() {
        assertThat(enSql.badges()).containsExactlyInAnyOrderEntriesOf(enMemoria.badges());
        assertThat(enSql.badges().get("trending")).isEqualTo(2L);
    }

    @Test
    @DisplayName("Categorías: capitalizadas igual, ordenadas por conteo")
    void categorias() {
        assertThat(enSql.categorias()).containsExactlyEntriesOf(enMemoria.categorias());
    }

    @Test
    @DisplayName("Marcas y subcategorías conservan su orden propio")
    void marcasYSubcategorias() {
        assertThat(enSql.marcas()).containsExactlyEntriesOf(enMemoria.marcas());
        assertThat(enSql.subCategorias()).containsExactlyEntriesOf(enMemoria.subCategorias());
    }

    @Test
    @DisplayName("Género y atributos visuales: mismo contenido")
    void generoYVisuales() {
        assertThat(enSql.generos()).containsExactlyInAnyOrderEntriesOf(enMemoria.generos());
        assertThat(enSql.fits()).containsExactlyInAnyOrderEntriesOf(enMemoria.fits());
        assertThat(enSql.estampados()).containsExactlyInAnyOrderEntriesOf(enMemoria.estampados());
        assertThat(enSql.escotes()).containsExactlyInAnyOrderEntriesOf(enMemoria.escotes());
        assertThat(enSql.colorDominantes()).containsExactlyInAnyOrderEntriesOf(enMemoria.colorDominantes());
    }

    @Test
    @DisplayName("El resumen da el rango de precios y el conteo por sitio del catálogo persistido")
    void resumen() {
        CatalogResumen r = repo.resumen();

        assertThat(r.minPrecio()).isEqualTo(1500.0);
        assertThat(r.maxPrecio()).isEqualTo(45000.0);
        assertThat(r.porSitio()).containsEntry("Freres", 2L).containsEntry("VCP", 1L);
        assertThat(r.total()).isEqualTo(3);
        assertThat(r.rubros()).containsEntry("indumentaria", 3L);
        assertThat(r.gymrat()).isZero();
        assertThat(r.packs()).isZero();
    }

    private List<Product> dataset() {
        return List.of(
                producto("https://s.com/1", "Remera", 1500, "Freres", "Remera", "hombre",
                        List.of("S", "M"), List.of("trending"), "Nike", "Basicas", "regular"),
                producto("https://s.com/2", "Remera 2", 2500, "Freres", "Remera", "hombre",
                        List.of("XL", "38"), List.of("trending", "below_market"), "Nike", "Basicas", ""),
                producto("https://s.com/3", "Zapatilla", 45000, "VCP", "Zapatilla", "mujer",
                        List.of("40"), List.of(), "Puma", "Running", "oversize")
        );
    }

    private Product producto(String url, String nombre, double precio, String sitio, String categoria,
                             String genero, List<String> talles, List<String> badges, String marca,
                             String subCategoria, String fit) {
        Product.MlScore ml = new Product.MlScore(70, badges, false, "estable", 50, 0.0, "standard");
        return Product.builder()
                .sitio(sitio)
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria(categoria)
                .genero(genero)
                .talles(talles)
                .ml(ml)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria(subCategoria)
                .visual(new Product.VisualAttrs(fit, "", "", ""))
                .build();
    }
}

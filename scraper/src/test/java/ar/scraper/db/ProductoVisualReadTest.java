package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.Facets;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Visual attributes")
@DisplayName("producto_visual — every read path rebuilds VisualAttrs, filters and counts it from the lookups")
class ProductoVisualReadTest extends PostgresTestBase {

    private static final String COMPLETA = "https://site.com/visual-completa";
    private static final String SOLO_COLOR = "https://site.com/visual-solo-color";
    private static final String SIN_VISUAL = "https://site.com/visual-ninguno";

    private DatabaseService db;
    private CatalogQueryRepository repo;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        db.upsertProductos(List.of(
                producto(COMPLETA, new Product.VisualAttrs("oversize", "liso", "capucha", "azul")),
                producto(SOLO_COLOR, new Product.VisualAttrs("", "", "", "rojo")),
                producto(SIN_VISUAL, Product.VisualAttrs.EMPTY)));
    }

    @Test
    @DisplayName("the full load gives each product the attributes it has, an empty string where it has none, and EMPTY with no row")
    void cargarProductos() {
        List<Product> cargados = db.cargarProductos();

        assertThat(visualDe(cargados, COMPLETA)).isEqualTo(new Product.VisualAttrs("oversize", "liso", "capucha", "azul"));
        assertThat(visualDe(cargados, SOLO_COLOR)).isEqualTo(new Product.VisualAttrs("", "", "", "rojo"));
        assertThat(visualDe(cargados, SIN_VISUAL)).isEqualTo(Product.VisualAttrs.EMPTY);
    }

    @Test
    @DisplayName("a load by url and a single-product lookup agree with the full load")
    void cargaPorUrlYObtener() {
        assertThat(visualDe(db.cargarProductosPorUrl(List.of(SOLO_COLOR, SIN_VISUAL)), SOLO_COLOR))
                .isEqualTo(new Product.VisualAttrs("", "", "", "rojo"));
        assertThat(db.obtenerProducto(COMPLETA)).get().extracting(Product::visual)
                .isEqualTo(new Product.VisualAttrs("oversize", "liso", "capucha", "azul"));
        assertThat(db.obtenerProducto(SIN_VISUAL)).get().extracting(Product::visual)
                .isEqualTo(Product.VisualAttrs.EMPTY);
    }

    @Test
    @DisplayName("the catalog page carries the visual attributes of each row")
    void paginaDelCatalogo() {
        List<Product> pagina = repo.buscar(CatalogFilter.todo(), "precio", 1, 50).productos();

        assertThat(pagina).hasSize(3);
        assertThat(visualDe(pagina, COMPLETA)).isEqualTo(new Product.VisualAttrs("oversize", "liso", "capucha", "azul"));
        assertThat(visualDe(pagina, SIN_VISUAL)).isEqualTo(Product.VisualAttrs.EMPTY);
    }

    @Test
    @DisplayName("each visual filter keeps only the rows that have that value, whatever the case of the parameter")
    void filtros() {
        assertThat(urls(filtro("oversize", null, null, null))).containsExactly(COMPLETA);
        assertThat(urls(filtro(null, "LISO", null, null))).containsExactly(COMPLETA);
        assertThat(urls(filtro(null, null, "Capucha", null))).containsExactly(COMPLETA);
        assertThat(urls(filtro(null, null, null, "rojo"))).containsExactly(SOLO_COLOR);
        assertThat(urls(filtro("regular", null, null, null))).isEmpty();
        assertThat(urls(filtro("oversize", null, null, "rojo"))).isEmpty();
        assertThat(urls(filtro(null, null, null, null))).containsExactlyInAnyOrder(COMPLETA, SOLO_COLOR, SIN_VISUAL);
    }

    @Test
    @DisplayName("the facets count each attribute once per product that has it and never count the missing ones")
    void facetas() {
        Facets facetas = repo.facetas();

        assertThat(facetas.fits()).containsExactlyInAnyOrderEntriesOf(java.util.Map.of("oversize", 1L));
        assertThat(facetas.estampados()).containsExactlyInAnyOrderEntriesOf(java.util.Map.of("liso", 1L));
        assertThat(facetas.escotes()).containsExactlyInAnyOrderEntriesOf(java.util.Map.of("capucha", 1L));
        assertThat(facetas.colorDominantes()).containsExactlyInAnyOrderEntriesOf(java.util.Map.of("azul", 1L, "rojo", 1L));
    }

    private List<Product> filtro(String fit, String estampado, String escote, String color) {
        CatalogFilter f = new CatalogFilter(null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, fit, estampado, escote, color, null, null);
        return repo.buscar(f, "precio", 1, 50).productos();
    }

    private static List<String> urls(List<Product> productos) {
        return productos.stream().map(Product::url).toList();
    }

    private static Product.VisualAttrs visualDe(List<Product> productos, String url) {
        return productos.stream().filter(p -> url.equals(p.url())).findFirst().orElseThrow().visual();
    }

    private Product producto(String url, Product.VisualAttrs visual) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Remera " + url)
                .precio(15000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visual)
                .build();
    }
}

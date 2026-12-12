package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.SegmentoFaceta;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("segmento API")
@DisplayName("segmento — loaded with its path, filterable with its descendants, stats readable by slug")
class SegmentoApiTest extends PostgresTestBase {

    private static final String CATEGORIA = "almacenamiento";
    private static final String SUB = "almacenamiento/nvme";
    private static final String UN_TERA = "almacenamiento/nvme/1tb";
    private static final String DOS_TERAS = "almacenamiento/nvme/2tb";
    private static final String URL_1TB = "https://api.test/ssd-1tb";
    private static final String URL_2TB = "https://api.test/ssd-2tb";
    private static final String URL_SIN_CAPACIDAD = "https://api.test/ssd-sin-capacidad";
    private static final String URL_SIN_SEGMENTO = "https://api.test/sin-segmento";
    private static final String ORDEN = "precio";

    private DatabaseService db;
    private CatalogQueryRepository catalogo;
    private CategoriaStatsRepository stats;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        catalogo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        stats = new CategoriaStatsRepository(dataSource());
        assertThat(db.upsertProductos(List.of(
                ssd(URL_1TB, 1000, 100000), ssd(URL_2TB, 2000, 200000), ssd(URL_SIN_CAPACIDAD, 0, 300000),
                sinSegmento(URL_SIN_SEGMENTO))).nuevos()).isEqualTo(4);
    }

    private static Product ssd(String url, int gb, double precio) {
        return Product.builder().sitio("Sitio").nombre("SSD " + url).precio(precio).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria("Almacenamiento").subCategoria("nvme").genero("unisex")
                .talles(List.of()).ml(Product.MlScore.EMPTY).rubro("tecnologia")
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).visual(Product.VisualAttrs.EMPTY)
                .atributos(new AtributosAlmacenamiento(gb, TipoAlmacenamiento.NVME))
                .build();
    }

    private static Product sinSegmento(String url) {
        return ssd(url, 0, 400000).toBuilder().categoria(null).subCategoria("").build();
    }

    private List<String> urlsDe(String slug) {
        return catalogo.buscar(CatalogFilter.todo().conSegmento(slug), ORDEN, 1, 50).productos().stream()
                .map(Product::url).sorted().toList();
    }

    @Test
    @DisplayName("a loaded product carries its segment and the path from the root to its leaf")
    void loadedProductCarriesItsPath() {
        Product p = db.productos().obtenerProductoPorKey(ar.scraper.catalog.ProductKey.of(URL_1TB)).orElseThrow();

        SegmentoRef segmento = p.segmento();
        assertThat(segmento.slug()).isEqualTo(UN_TERA);
        assertThat(segmento.etiqueta()).isEqualTo("Almacenamiento · NVMe · 1 TB");
        assertThat(segmento.capacidad()).isEqualTo("1tb");
        assertThat(segmento.ruta()).extracting(SegmentoRef.Nodo::slug).containsExactly(CATEGORIA, SUB, UN_TERA);
        assertThat(segmento.ruta()).extracting(SegmentoRef.Nodo::etiqueta)
                .containsExactly("Almacenamiento", "Almacenamiento · NVMe", "Almacenamiento · NVMe · 1 TB");
    }

    @Test
    @DisplayName("a product whose leaf is the sub node has a two-step path and no capacity")
    void subLeafHasATwoStepPath() {
        Product p = db.productos().obtenerProductoPorKey(ar.scraper.catalog.ProductKey.of(URL_SIN_CAPACIDAD)).orElseThrow();

        assertThat(p.segmento().slug()).isEqualTo(SUB);
        assertThat(p.segmento().capacidad()).isEmpty();
        assertThat(p.segmento().ruta()).extracting(SegmentoRef.Nodo::slug).containsExactly(CATEGORIA, SUB);
    }

    @Test
    @DisplayName("a product with no category has no segment")
    void noCategoryNoSegment() {
        Product p = db.productos().obtenerProductoPorKey(ar.scraper.catalog.ProductKey.of(URL_SIN_SEGMENTO)).orElseThrow();

        assertThat(p.segmento()).isNull();
    }

    @Test
    @DisplayName("the path derived in the mapper is the padre_id chain stored in the table")
    void derivedPathMatchesTheStoredChain() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource());
        for (String url : List.of(URL_1TB, URL_2TB, URL_SIN_CAPACIDAD)) {
            List<String> almacenada = jdbc.queryForList(
                    "WITH RECURSIVE r(id, slug, nivel) AS (SELECT s.id, s.slug, 0 FROM productos p JOIN segmento s ON s.id = p.segmento_id "
                            + "WHERE p.url = ? UNION ALL SELECT s.id, s.slug, r.nivel + 1 FROM segmento s JOIN r ON s.id = "
                            + "(SELECT padre_id FROM segmento WHERE id = r.id)) SELECT slug FROM r ORDER BY nivel DESC",
                    String.class, url);
            Product p = db.productos().obtenerProductoPorKey(ar.scraper.catalog.ProductKey.of(url)).orElseThrow();

            assertThat(p.segmento().ruta()).extracting(SegmentoRef.Nodo::slug).containsExactlyElementsOf(almacenada);
        }
    }

    @Test
    @DisplayName("the facet tree counts every active product under each node, parents first, and leaves out empty nodes")
    void facetTreeRollsUpActiveProducts() {
        List<SegmentoFaceta> arbol = catalogo.facetas().segmentos();

        assertThat(arbol).extracting(SegmentoFaceta::slug)
                .containsExactly(CATEGORIA, SUB, UN_TERA, DOS_TERAS);
        assertThat(arbol).extracting(SegmentoFaceta::n).containsExactly(3L, 3L, 1L, 1L);
        assertThat(arbol).extracting(SegmentoFaceta::padre).containsExactly(null, CATEGORIA, SUB, SUB);
        assertThat(arbol.get(2).etiqueta()).isEqualTo("Almacenamiento · NVMe · 1 TB");
    }

    @Test
    @DisplayName("a discontinued product is not counted in the facet tree")
    void facetTreeIgnoresInactiveProducts() {
        db.productos().marcarDescontinuado(URL_2TB);

        List<SegmentoFaceta> arbol = catalogo.facetas().segmentos();

        assertThat(arbol).extracting(SegmentoFaceta::slug).containsExactly(CATEGORIA, SUB, UN_TERA);
        assertThat(arbol.get(0).n()).isEqualTo(2L);
    }

    @Test
    @DisplayName("filtering by a leaf keeps only that leaf")
    void leafFilterKeepsOnlyTheLeaf() {
        assertThat(urlsDe(UN_TERA)).containsExactly(URL_1TB);
        assertThat(urlsDe(DOS_TERAS)).containsExactly(URL_2TB);
    }

    @Test
    @DisplayName("filtering by an inner node keeps the node and every descendant")
    void innerNodeFilterKeepsDescendants() {
        assertThat(urlsDe(SUB)).containsExactly(URL_1TB, URL_2TB, URL_SIN_CAPACIDAD);
        assertThat(urlsDe(CATEGORIA)).containsExactly(URL_1TB, URL_2TB, URL_SIN_CAPACIDAD);
    }

    @Test
    @DisplayName("an unknown or blank slug filters nothing out or in as expected, and is bound as a parameter")
    void unknownBlankAndHostileSlugs() {
        assertThat(urlsDe("no/existe")).isEmpty();
        assertThat(urlsDe(CATEGORIA + "' OR '1'='1")).isEmpty();
        assertThat(catalogo.buscar(CatalogFilter.todo().conSegmento(null), ORDEN, 1, 50).total()).isEqualTo(4);
        assertThat(catalogo.buscar(CatalogFilter.todo().conSegmento("  "), ORDEN, 1, 50).total()).isEqualTo(4);
    }

    @Test
    @DisplayName("the segment filter composes with the other filters and keeps the total")
    void composesWithOtherFilters() {
        var pagina = catalogo.buscar(CatalogFilter.todo().conSegmento(SUB).conRangoPrecio(150000.0, 250000.0), ORDEN, 1, 50);

        assertThat(pagina.productos()).extracting(Product::url).containsExactly(URL_2TB);
        assertThat(pagina.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("stats are read by segment slug with the segment label, and unknown slugs are skipped")
    void statsAreReadBySlug() {
        db.productos().actualizarMl(List.of(ssd(URL_1TB, 1000, 100000).toBuilder()
                .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard", SUB)).build()),
                Map.of(SUB, new SegmentoStats(51, 340000, 339990, 330000, 40000, 11.8, 310000, 370000, 60000, 25000,
                        220000, 460000)));

        var leidas = stats.paraSegmentos(List.of(SUB, "no/existe"));

        assertThat(leidas).containsOnlyKeys(SUB);
        assertThat(leidas.get(SUB).etiqueta()).isEqualTo("Almacenamiento · NVMe");
        assertThat(leidas.get(SUB).stats().n()).isEqualTo(51);
        assertThat(leidas.get(SUB).stats().median()).isEqualTo(339990);
        assertThat(stats.paraSegmentos(List.of())).isEmpty();
    }

    @Test
    @DisplayName("the keyset cursor walks a segmento filter without skipping or repeating rows")
    void cursorWalksTheSegmentFilter() {
        java.util.List<String> vistos = new java.util.ArrayList<>();
        ar.scraper.catalog.CatalogCursor cursor = null;
        for (int guard = 0; guard < 10; guard++) {
            var pagina = catalogo.buscarPorCursor(CatalogFilter.todo().conSegmento(SUB), "precio_asc", cursor, 1,
                    java.util.Optional.empty());
            pagina.productos().forEach(p -> vistos.add(p.url()));
            if (pagina.siguiente() == null) break;
            cursor = pagina.siguiente();
        }

        assertThat(vistos).containsExactly(URL_1TB, URL_2TB, URL_SIN_CAPACIDAD);
    }
}

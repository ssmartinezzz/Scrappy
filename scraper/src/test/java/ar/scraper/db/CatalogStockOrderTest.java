package ar.scraper.db;

import ar.scraper.catalog.CatalogCursor;
import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogKeysetPage;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("catalog order — confirmed sold-out rows go last under every orden")
class CatalogStockOrderTest extends PostgresTestBase {

    private static final String EN = "http://x.test/en";
    private static final String DESC = "http://x.test/desc";
    private static final String SIN_BARATO = "http://x.test/sin-barato";
    private static final String SIN_CARO = "http://x.test/sin-caro";
    private static final String VIEJO = "http://x.test/viejo";
    private static final String EN_CARO = "http://x.test/en-caro";

    private CatalogQueryRepository repo;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        var stats = db.upsertProductos(List.of(
                producto(EN, "Remera lisa", 100, 40, true),
                producto(DESC, "Remera lisa desconocida", 200, 50, null),
                producto(SIN_BARATO, "Remera lisa agotada", 10, 99, false),
                producto(SIN_CARO, "Remera lisa agotada cara", 900, 98, false),
                producto(VIEJO, "Remera lisa vieja", 50, 60, false),
                producto(EN_CARO, "Remera lisa premium", 500, 30, true)));
        assertThat(stats.nuevos()).isEqualTo(6);
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE productos SET stock_chequeado_at = "
                     + "stock_chequeado_at - interval '30 days' WHERE url = ?")) {
            ps.setString(1, VIEJO);
            assertThat(ps.executeUpdate()).isEqualTo(1);
        }
    }

    private List<String> urls(CatalogFilter filtro, String orden) {
        return repo.buscar(filtro, orden, 1, 50).productos().stream().map(Product::url).toList();
    }

    @Test
    @DisplayName("precio_asc: in stock and unknown first by price, sold out last by price")
    void precioAsc() {
        assertThat(urls(CatalogFilter.todo(), "precio_asc"))
                .containsExactly(VIEJO, EN, DESC, EN_CARO, SIN_BARATO, SIN_CARO);
    }

    @Test
    @DisplayName("precio_desc: the tier still comes first, price descends inside each tier")
    void precioDesc() {
        assertThat(urls(CatalogFilter.todo(), "precio_desc"))
                .containsExactly(EN_CARO, DESC, EN, VIEJO, SIN_CARO, SIN_BARATO);
    }

    @Test
    @DisplayName("ml_score: the best-scored sold-out row does not beat a lower-scored in-stock one")
    void mlScore() {
        assertThat(urls(CatalogFilter.todo(), "ml_score"))
                .containsExactly(VIEJO, DESC, EN, EN_CARO, SIN_BARATO, SIN_CARO);
    }

    @Test
    @DisplayName("a search keeps the tiering")
    void conBusqueda() {
        assertThat(urls(CatalogFilter.todo().conQ("agotada"), "precio_asc"))
                .containsExactly(SIN_BARATO, SIN_CARO);
        assertThat(urls(CatalogFilter.todo().conQ("lisa"), "precio_asc"))
                .containsExactly(VIEJO, EN, DESC, EN_CARO, SIN_BARATO, SIN_CARO);
    }

    @Test
    @DisplayName("a sold-out flag older than the vigencia is tier 0")
    void viejoEsTierCero() {
        List<String> urls = urls(CatalogFilter.todo(), "precio_asc");
        assertThat(urls.indexOf(VIEJO)).isLessThan(urls.indexOf(SIN_BARATO));
    }

    @Test
    @DisplayName("the total is unchanged by ordering")
    void totalIntacto() {
        assertThat(repo.buscar(CatalogFilter.todo(), "precio_asc", 1, 50).total()).isEqualTo(6);
    }

    @Test
    @DisplayName("keyset pages of 2 cross the tier boundary with no gaps and no repeats, both directions")
    void cursorCruzaElLimite() {
        for (String orden : List.of("precio_asc", "precio_desc")) {
            List<String> vistos = new ArrayList<>();
            CatalogCursor cursor = null;
            for (int guard = 0; guard < 20; guard++) {
                CatalogKeysetPage p = repo.buscarPorCursor(CatalogFilter.todo(), orden, cursor, 2, Optional.empty());
                p.productos().forEach(x -> vistos.add(x.url()));
                cursor = p.siguiente();
                if (cursor == null) break;
            }
            assertThat(vistos).as(orden).isEqualTo(urls(CatalogFilter.todo(), orden));
            assertThat(vistos).as(orden).doesNotHaveDuplicates().hasSize(6);
        }
    }

    @Test
    @DisplayName("an offset page that straddles the tier boundary takes rows from both tiers")
    void paginaQueCruzaElLimite() {
        var pagina = repo.buscar(CatalogFilter.todo(), "precio_asc", 2, 3);

        assertThat(pagina.productos()).extracting(Product::url).containsExactly(EN_CARO, SIN_BARATO, SIN_CARO);
        assertThat(pagina.total()).isEqualTo(6);
    }

    @Test
    @DisplayName("an offset page fully inside the sold-out tier skips tier 0 by its count")
    void paginaDentroDelTier1() {
        assertThat(repo.buscar(CatalogFilter.todo(), "precio_asc", 5, 1).productos())
                .extracting(Product::url).containsExactly(SIN_BARATO);
        assertThat(repo.buscar(CatalogFilter.todo(), "precio_asc", 6, 1).productos())
                .extracting(Product::url).containsExactly(SIN_CARO);
        assertThat(repo.buscar(CatalogFilter.todo(), "precio_desc", 3, 2).productos())
                .extracting(Product::url).containsExactly(SIN_CARO, SIN_BARATO);
    }

    @Test
    @DisplayName("every offset page of every size concatenates to the full ordered list")
    void paginasOffsetReconstruyenLaLista() {
        for (String orden : List.of("precio_asc", "precio_desc", "ml_score")) {
            List<String> completa = urls(CatalogFilter.todo(), orden);
            for (int size = 1; size <= 4; size++) {
                List<String> vistos = new ArrayList<>();
                for (int page = 1; page <= 6; page++) {
                    repo.buscar(CatalogFilter.todo(), orden, page, size).productos()
                            .forEach(x -> vistos.add(x.url()));
                }
                assertThat(vistos).as(orden + " size " + size).isEqualTo(completa);
            }
        }
    }

    @Test
    @DisplayName("precio_desc keyset pages of 3 cross the boundary and carry rank 1 afterwards")
    void cursorDescCruzaElLimite() {
        CatalogKeysetPage primera = repo.buscarPorCursor(CatalogFilter.todo(), "precio_desc", null, 3, Optional.empty());
        assertThat(primera.productos()).extracting(Product::url).containsExactly(EN_CARO, DESC, EN);
        assertThat(primera.siguiente().rank()).isZero();

        CatalogKeysetPage segunda = repo.buscarPorCursor(CatalogFilter.todo(), "precio_desc", primera.siguiente(), 3,
                Optional.empty());
        assertThat(segunda.productos()).extracting(Product::url).containsExactly(VIEJO, SIN_CARO, SIN_BARATO);
        assertThat(segunda.siguiente()).isNull();
    }

    @Test
    @DisplayName("the cursor of the last in-stock row carries rank 0, the first sold-out row rank 1")
    void cursorLlevaElRank() {
        CatalogKeysetPage enStock = repo.buscarPorCursor(CatalogFilter.todo(), "precio_asc", null, 4, Optional.empty());
        assertThat(enStock.siguiente().rank()).isZero();
        CatalogKeysetPage sinStock = repo.buscarPorCursor(CatalogFilter.todo(), "precio_asc", enStock.siguiente(), 1,
                Optional.empty());
        assertThat(sinStock.productos()).extracting(Product::url).containsExactly(SIN_BARATO);
        assertThat(sinStock.siguiente().rank()).isEqualTo(1);
    }

    private static Product producto(String url, String nombre, double precio, int score, Boolean enStock) {
        return Product.builder().sitio("Test").nombre(nombre).precio(precio).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria("Remera").genero("unisex")
                .talles(List.of("M")).rubro("indumentaria").enStock(enStock)
                .ml(new Product.MlScore(score, List.of(), false, "estable", 50, 0.0, "standard")).build();
    }
}

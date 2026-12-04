package ar.scraper.db;

import ar.scraper.catalog.CatalogCursor;
import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogKeysetPage;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("text search — the trigram-fenced read orders and filters exactly like the plain read")
class CatalogTextSearchFenceTest extends PostgresTestBase {

    private static final List<String> ORDENES = List.of("precio_asc", "precio_desc", "nombre_asc", "ml_score",
            "mercado_asc", "baja_historica", "desc_pct");

    private CatalogQueryRepository repo;
    private final List<Product> sembrados = new ArrayList<>();

    @BeforeEach
    void setUp() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        String[] nombres = {"Zapatilla running", "Zapatilla urbana", "Remera oversize", "Notebook gamer",
                "Zapatillas trail", "Buzo canguro", "Zapa chica", "Notebook oficina"};
        for (int i = 0; i < 24; i++) {
            sembrados.add(producto("http://x.test/p" + String.format("%02d", i), nombres[i % nombres.length] + " " + i,
                    1000 + (i * 37 % 11) * 100, 20 + (i * 13 % 70), i % 3 == 0 ? 3000.0 : null,
                    i % 5 == 0 ? Boolean.FALSE : (i % 4 == 0 ? null : Boolean.TRUE)));
        }
        db.upsertProductos(List.copyOf(sembrados));
        JdbcTemplate jdbc = new JdbcTemplate(dataSource());
        jdbc.update("DELETE FROM precio_historico");
        for (int i = 0; i < 24; i += 2) {
            String url = "http://x.test/p" + String.format("%02d", i);
            jdbc.update("INSERT INTO precio_historico (url, precio, fecha) VALUES (?, ?, DATE '2026-10-01')", url, 5000 - i * 10);
            jdbc.update("INSERT INTO precio_historico (url, precio, fecha) VALUES (?, ?, DATE '2026-10-20')", url, 1000 + i * 50);
        }
    }

    private List<String> todo(String orden) {
        return repo.buscar(CatalogFilter.todo(), orden, 1, 100).productos().stream().map(Product::url).toList();
    }

    private List<String> conQ(String q, String orden) {
        return repo.buscar(CatalogFilter.todo().conQ(q), orden, 1, 100).productos().stream().map(Product::url).toList();
    }

    private List<String> esperado(String q, String orden) {
        List<String> coinciden = sembrados.stream()
                .filter(p -> p.nombre().toLowerCase().contains(q.toLowerCase())).map(Product::url).toList();
        return todo(orden).stream().filter(coinciden::contains).toList();
    }

    @Test
    @DisplayName("three or more characters: same rows, same order as filtering the unsearched list, every orden")
    void trigramaIgualAlOrdenGlobal() {
        for (String orden : ORDENES) {
            for (String q : List.of("zapatilla", "notebook", "zap")) {
                List<String> real = conQ(q, orden);
                assertThat(real).as(q + " " + orden).isNotEmpty().isEqualTo(esperado(q, orden));
            }
        }
    }

    @Test
    @DisplayName("fewer than three characters keep the plain read and the same semantics")
    void cortoIgualAlOrdenGlobal() {
        for (String orden : ORDENES) {
            assertThat(conQ("za", orden)).as(orden).isNotEmpty().isEqualTo(esperado("za", orden));
        }
    }

    @Test
    @DisplayName("the total and a no-match search are unaffected")
    void totalYSinResultados() {
        assertThat(repo.buscar(CatalogFilter.todo().conQ("notebook"), "precio_asc", 1, 3).total()).isEqualTo(6);
        assertThat(conQ("inexistente", "precio_asc")).isEmpty();
    }

    @Test
    @DisplayName("offset pages of a fenced search concatenate to the full list")
    void paginasOffset() {
        List<String> vistos = new ArrayList<>();
        for (int page = 1; page <= 10; page++) {
            repo.buscar(CatalogFilter.todo().conQ("zapatilla"), "precio_asc", page, 4).productos()
                    .forEach(x -> vistos.add(x.url()));
        }
        assertThat(vistos).isEqualTo(conQ("zapatilla", "precio_asc"));
    }

    @Test
    @DisplayName("keyset pages of a fenced search walk the same rows, in the same order for precio_asc")
    void paginasCursor() {
        for (String orden : List.of("precio_asc", "precio_desc")) {
            List<String> vistos = new ArrayList<>();
            CatalogCursor cursor = null;
            for (int guard = 0; guard < 50; guard++) {
                CatalogKeysetPage p = repo.buscarPorCursor(CatalogFilter.todo().conQ("zapatilla"), orden, cursor, 3,
                        Optional.empty());
                p.productos().forEach(x -> vistos.add(x.url()));
                cursor = p.siguiente();
                if (cursor == null) break;
            }
            assertThat(vistos).as(orden).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(conQ("zapatilla", orden));
            if ("precio_asc".equals(orden)) assertThat(vistos).isEqualTo(conQ("zapatilla", orden));
        }
    }

    private static Product producto(String url, String nombre, double precio, int score, Double precioOrig, Boolean enStock) {
        return Product.builder().sitio("Test").nombre(nombre).precio(precio).precioOriginal(precioOrig).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria("Remera").genero("unisex")
                .talles(List.of("M")).rubro("indumentaria").enStock(enStock)
                .ml(new Product.MlScore(score, List.of(), false, "estable", 50, 0.0, "standard")).build();
    }
}

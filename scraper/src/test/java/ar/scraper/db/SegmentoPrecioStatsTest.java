package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import ar.scraper.catalog.SegmentoStats;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Persistence")
@Feature("segmento_precio_stats")
@DisplayName("segmento_precio_stats — the stats and the products that point at them are written together")
class SegmentoPrecioStatsTest extends PostgresTestBase {

    private static final String HOJA = "almacenamiento/nvme/1tb";
    private static final String SUB = "almacenamiento/nvme";
    private static final String CATEGORIA = "almacenamiento";
    private static final String A = "https://stats.test/a";
    private static final String B = "https://stats.test/b";
    private static final String SELECT_SCORE = "SELECT ml_score FROM productos WHERE url = ?";
    private static final String BOMBA = "stats_test_boom";

    private DatabaseService db;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        jdbc = new JdbcTemplate(dataSource());
        assertThat(db.upsertProductos(List.of(producto(A, 50, ""), producto(B, 50, ""))).nuevos()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM segmento", Integer.class)).isEqualTo(3);
    }

    @AfterEach
    void sinBomba() {
        jdbc.execute("DROP TRIGGER IF EXISTS " + BOMBA + " ON productos");
        jdbc.execute("DROP FUNCTION IF EXISTS " + BOMBA + "()");
    }

    private static Product producto(String url, int score, String segmento) {
        Product.MlScore ml = new Product.MlScore(score, List.of(), false, "estable", score, 0.0, "standard", "", segmento);
        return Product.builder().sitio("Sitio").nombre("SSD " + url).precio(100000.0).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria("Almacenamiento").subCategoria("nvme").genero("unisex")
                .talles(List.of()).ml(ml).rubro("tecnologia")
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).visual(Product.VisualAttrs.EMPTY)
                .atributos(new ar.scraper.model.atributos.AtributosAlmacenamiento(1000,
                        ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento.NVME))
                .build();
    }

    private static Map<String, SegmentoStats> stats(Map<String, Integer> nPorSlug) {
        Map<String, SegmentoStats> out = new java.util.LinkedHashMap<>();
        nPorSlug.forEach((slug, n) -> out.put(slug,
                new SegmentoStats(n, 340000, 339990, 330000, 40000, 11.8, 310000, 370000, 60000, 25000, 220000, 460000)));
        return out;
    }

    private void aplicar(List<Product> productos, Map<String, SegmentoStats> stats) {
        db.productos().actualizarMl(productos, stats);
    }

    private List<String> slugsConStats() {
        return jdbc.queryForList("SELECT s.slug FROM segmento_precio_stats t JOIN segmento s ON s.id = t.segmento_id ORDER BY s.slug",
                String.class);
    }

    private String segmentoDe(String url) {
        return jdbc.queryForObject("SELECT s.slug FROM productos p LEFT JOIN segmento s ON s.id = p.ml_segmento_id WHERE p.url = ?",
                String.class, url);
    }

    @Test
    @DisplayName("a re-applied ML run stores the twelve stats and points the product at the node it was scored against")
    void actualizarMlGuardaStatsYProducto() {
        aplicar(List.of(producto(A, 12, HOJA)), stats(Map.of(HOJA, 51)));

        assertThat(slugsConStats()).containsExactly(HOJA);
        assertThat(segmentoDe(A)).isEqualTo(HOJA);
        Map<String, Object> fila = jdbc.queryForMap("SELECT * FROM segmento_precio_stats");
        assertThat(fila).containsEntry("n", 51).containsEntry("median", 339990L).containsEntry("cv", 11.8)
                .containsEntry("fence_high", 460000L);
        assertThat(db.productos().obtenerProducto(A).orElseThrow().ml().segmento()).isEqualTo(HOJA);
        assertThat(db.productos().obtenerProducto(B).orElseThrow().ml().segmento()).isEmpty();
    }

    @Test
    @DisplayName("the scrape upsert writes the stats and the product row in one go")
    void upsertGuardaStatsYProducto() {
        var resultado = db.upsertProductos(List.of(producto(A, 33, SUB)), null, java.util.Set.of(),
                ar.scraper.model.promo.PromosDeCorrida.VACIO, stats(Map.of(SUB, 20)));

        assertThat(resultado.nuevos() + resultado.actualizados() + resultado.sinCambios()).isEqualTo(1);
        assertThat(slugsConStats()).containsExactly(SUB);
        assertThat(segmentoDe(A)).isEqualTo(SUB);
        assertThat(jdbc.queryForObject(SELECT_SCORE, Integer.class, A)).isEqualTo(33);
    }

    @Test
    @DisplayName("a slug that is no segment is skipped with a log line and never aborts the write")
    void slugDesconocido() {
        aplicar(List.of(producto(A, 12, HOJA), producto(B, 12, "no/existe")),
                stats(Map.of(HOJA, 51, "no/existe", 10)));

        assertThat(slugsConStats()).containsExactly(HOJA);
        assertThat(segmentoDe(A)).isEqualTo(HOJA);
        assertThat(segmentoDe(B)).isNull();
        assertThat(jdbc.queryForObject(SELECT_SCORE, Integer.class, B)).isEqualTo(12);
    }

    @Test
    @DisplayName("a product whose node has no stats row points at nothing instead of at a node without stats")
    void sinFilaDeStatsNoApunta() {
        aplicar(List.of(producto(A, 12, SUB)), stats(Map.of(HOJA, 51)));

        assertThat(segmentoDe(A)).isNull();
    }

    private static Product conSubFueraDelVocabulario(Product p) {
        return p.toBuilder().subCategoria("NVMe").build();
    }

    @Test
    @DisplayName("a sub outside the vocabulary never leaves the product pointing at a node outside its own segment path")
    void subFueraDelVocabularioNoApuntaFueraDeLaRuta() {
        Product ajeno = conSubFueraDelVocabulario(producto("https://stats.test/c", 12, SUB));

        db.upsertProductos(List.of(ajeno), null, java.util.Set.of(),
                ar.scraper.model.promo.PromosDeCorrida.VACIO, stats(Map.of(SUB, 20)));
        assertThat(segmentoDe("https://stats.test/c")).isNull();

        aplicar(List.of(ajeno), stats(Map.of(SUB, 20)));
        assertThat(segmentoDe("https://stats.test/c")).isNull();
    }

    @Test
    @DisplayName("an ancestor of the product's own segment is kept")
    void ancestroDeLaRutaSeConserva() {
        aplicar(List.of(producto(A, 12, CATEGORIA)), stats(Map.of(CATEGORIA, 80)));

        assertThat(segmentoDe(A)).isEqualTo(CATEGORIA);
    }

    @Test
    @DisplayName("a second run overwrites the stats of the node instead of adding a row")
    void upsertDeStats() {
        aplicar(List.of(producto(A, 12, HOJA)), stats(Map.of(HOJA, 51)));
        aplicar(List.of(producto(A, 13, HOJA)), stats(Map.of(HOJA, 60)));

        assertThat(jdbc.queryForList("SELECT n FROM segmento_precio_stats", Integer.class)).containsExactly(60);
    }

    @Test
    @DisplayName("a failing product write rolls the stats back with it, and the product keeps its previous node")
    void rollbackDelUpdate() {
        aplicar(List.of(producto(A, 12, SUB)), stats(Map.of(SUB, 30)));
        jdbc.execute("CREATE FUNCTION " + BOMBA + "() RETURNS trigger AS $$ BEGIN "
                + "IF NEW.ml_score = 77 THEN RAISE EXCEPTION 'boom'; END IF; RETURN NEW; END; $$ LANGUAGE plpgsql");
        jdbc.execute("CREATE TRIGGER " + BOMBA + " BEFORE UPDATE ON productos FOR EACH ROW EXECUTE FUNCTION " + BOMBA + "()");

        assertThatThrownBy(() -> aplicar(List.of(producto(A, 13, HOJA), producto(B, 77, HOJA)), stats(Map.of(HOJA, 99))))
                .isInstanceOf(RuntimeException.class);

        assertThat(slugsConStats()).containsExactly(SUB);
        assertThat(segmentoDe(A)).isEqualTo(SUB);
        assertThat(segmentoDe(B)).isNull();
        assertThat(jdbc.queryForObject(SELECT_SCORE, Integer.class, A)).isEqualTo(12);
    }

    @Test
    @DisplayName("a failing scrape upsert rolls the stats back with it")
    void rollbackDelUpsert() {
        jdbc.execute("CREATE FUNCTION " + BOMBA + "() RETURNS trigger AS $$ BEGIN "
                + "IF NEW.ml_score = 77 THEN RAISE EXCEPTION 'boom'; END IF; RETURN NEW; END; $$ LANGUAGE plpgsql");
        jdbc.execute("CREATE TRIGGER " + BOMBA + " BEFORE INSERT OR UPDATE ON productos FOR EACH ROW EXECUTE FUNCTION " + BOMBA + "()");

        var resultado = db.upsertProductos(List.of(producto(A, 13, HOJA), producto(B, 77, HOJA)), null, java.util.Set.of(),
                ar.scraper.model.promo.PromosDeCorrida.VACIO, stats(Map.of(HOJA, 99)));

        assertThat(resultado.nuevos() + resultado.actualizados() + resultado.sinCambios()).isZero();
        assertThat(slugsConStats()).isEmpty();
        assertThat(segmentoDe(A)).isNull();
        assertThat(jdbc.queryForObject(SELECT_SCORE, Integer.class, A)).isEqualTo(50);
    }

    @Test
    @DisplayName("stats of a node this run did not use are pruned, unless a product still points at them")
    void poda() {
        aplicar(List.of(producto(A, 12, SUB)), stats(Map.of(SUB, 30, CATEGORIA, 40)));
        assertThat(slugsConStats()).containsExactly(CATEGORIA, SUB);

        aplicar(List.of(producto(B, 12, HOJA)), stats(Map.of(HOJA, 51)));

        assertThat(slugsConStats()).containsExactlyInAnyOrder(HOJA, SUB);
        assertThat(segmentoDe(A)).isEqualTo(SUB);
        assertThat(segmentoDe(B)).isEqualTo(HOJA);

        aplicar(List.of(producto(A, 12, HOJA)), stats(Map.of(HOJA, 52)));

        assertThat(slugsConStats()).containsExactly(HOJA);
    }

    @Test
    @DisplayName("an empty or missing stats payload prunes nothing")
    void sinStatsNoPoda() {
        aplicar(List.of(producto(B, 12, "")), stats(Map.of(CATEGORIA, 40)));
        assertThat(slugsConStats()).containsExactly(CATEGORIA);

        db.productos().actualizarMl(List.of(producto(B, 12, "")), Map.of());
        db.productos().actualizarMl(List.of(producto(B, 12, "")), null);
        db.productos().actualizarMl(List.of(producto(B, 12, "")));

        assertThat(slugsConStats()).containsExactly(CATEGORIA);
    }

    @Test
    @DisplayName("the schema itself refuses a product pointing at a node without stats, and the deletion of stats a product uses")
    void integridadReferencial() {
        aplicar(List.of(producto(A, 12, SUB)), stats(Map.of(SUB, 30)));
        Integer sinStats = jdbc.queryForObject("SELECT id FROM segmento WHERE slug = ?", Integer.class, HOJA);

        assertThatThrownBy(() -> jdbc.update("UPDATE productos SET ml_segmento_id = ? WHERE url = ?", sinStats, B))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM segmento_precio_stats"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

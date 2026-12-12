package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.catalog.Normalizacion;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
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
@Feature("Segmento")
@DisplayName("segmento — the leaf is persisted with the product, in the same transaction")
class SegmentoPersistenciaTest extends PostgresTestBase {

    private static final String SSD_1TB = "https://segmento.test/ssd-nvme-1tb";
    private static final String SSD_2TB = "https://segmento.test/ssd-nvme-2tb";
    private static final String REMERA = "https://segmento.test/remera-compresion";

    private DatabaseService db;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        jdbc = new JdbcTemplate(dataSource());
    }

    private static Product producto(String url, String categoria, String sub, String rubro, Atributos atributos) {
        return Product.builder()
                .sitio("Sitio").nombre("Producto " + url).precio(10000.0).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria(categoria).genero("unisex")
                .talles(List.of()).ml(Product.MlScore.EMPTY).rubro(rubro)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria(sub).visual(Product.VisualAttrs.EMPTY)
                .atributos(atributos)
                .build();
    }

    private static Product nvme(String url, int gb) {
        return producto(url, "Almacenamiento", "nvme", "tecnologia",
                new AtributosAlmacenamiento(gb, TipoAlmacenamiento.NVME));
    }

    private void upsertNuevo(Product... productos) {
        assertThat(db.upsertProductos(List.of(productos)).nuevos()).isEqualTo(productos.length);
    }

    private String slugDe(String url) {
        return jdbc.queryForObject("SELECT s.slug FROM productos p JOIN segmento s ON s.id = p.segmento_id WHERE p.url = ?",
                String.class, url);
    }

    private Integer segmentoIdDe(String url) {
        return jdbc.queryForObject("SELECT segmento_id FROM productos WHERE url = ?", Integer.class, url);
    }

    @Test
    @DisplayName("an upsert writes the product and its three segment nodes, parent to child")
    void upsertCreaLaCadena() {
        upsertNuevo(nvme(SSD_1TB, 1000));

        assertThat(slugDe(SSD_1TB)).isEqualTo("almacenamiento/nvme/1tb");
        List<Map<String, Object>> nodos = jdbc.queryForList(
                "SELECT s.slug, s.etiqueta, p.slug AS padre FROM segmento s LEFT JOIN segmento p ON p.id = s.padre_id ORDER BY s.id");
        assertThat(nodos).extracting(n -> n.get("slug"), n -> n.get("etiqueta"), n -> n.get("padre")).containsExactly(
                org.assertj.core.groups.Tuple.tuple("almacenamiento", "Almacenamiento", null),
                org.assertj.core.groups.Tuple.tuple("almacenamiento/nvme", "Almacenamiento · NVMe", "almacenamiento"),
                org.assertj.core.groups.Tuple.tuple("almacenamiento/nvme/1tb", "Almacenamiento · NVMe · 1 TB", "almacenamiento/nvme"));
    }

    @Test
    @DisplayName("two products of the same leaf share one node, a different bucket adds only its own")
    void hojasCompartidas() {
        upsertNuevo(nvme(SSD_1TB, 1000), nvme(SSD_2TB, 2000));
        db.upsertProductos(List.of(nvme(SSD_1TB, 1000)));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM segmento", Integer.class)).isEqualTo(4);
        assertThat(slugDe(SSD_2TB)).isEqualTo("almacenamiento/nvme/2tb");
    }

    @Test
    @DisplayName("a product without a sub sits on the category node, a non-tech one on its sub node")
    void sinSubYSinCapacidad() {
        upsertNuevo(producto("https://segmento.test/ram-sin-sub", "RAM", null, "tecnologia", null),
                producto(REMERA, "Remera", "compresión", "indumentaria", null));

        assertThat(slugDe("https://segmento.test/ram-sin-sub")).isEqualTo("ram");
        assertThat(slugDe(REMERA)).isEqualTo("remera/compresion");
    }

    @Test
    @DisplayName("a sub outside the vocabulary is stored as NULL and the product sits on its category node")
    void subFueraDelVocabulario() {
        upsertNuevo(producto("https://segmento.test/sub-ajena", "Remera", "no-existe-en-el-vocabulario", "indumentaria", null));

        assertThat(slugDe("https://segmento.test/sub-ajena")).isEqualTo("remera");
    }

    @Test
    @DisplayName("a locked product keeps its segment when the scraper sends another leaf")
    void productoBloqueado() {
        upsertNuevo(nvme(SSD_1TB, 1000));
        Integer antes = segmentoIdDe(SSD_1TB);
        jdbc.update("UPDATE productos SET bloqueado_por = 'local', bloqueado_at = now() WHERE url = ?", SSD_1TB);

        db.upsertProductos(List.of(producto(SSD_1TB, "RAM", "ddr5", "tecnologia", null)));

        assertThat(segmentoIdDe(SSD_1TB)).isEqualTo(antes);
        assertThat(jdbc.queryForObject("SELECT categoria FROM productos WHERE url = ?", String.class, SSD_1TB))
                .isEqualTo("Almacenamiento");
    }

    @Test
    @DisplayName("a re-upsert that changes the leaf moves the product to the new node")
    void reUpsertMueveElProducto() {
        upsertNuevo(nvme(SSD_1TB, 1000));

        db.upsertProductos(List.of(nvme(SSD_1TB, 2000)));

        assertThat(slugDe(SSD_1TB)).isEqualTo("almacenamiento/nvme/2tb");
    }

    @Test
    @DisplayName("actualizarCategoria moves the segment with the category, in the same statement")
    void actualizarCategoria() {
        upsertNuevo(producto(REMERA, "Remera", "compresión", "indumentaria", null));

        db.actualizarCategoria(REMERA, "Pantalón");

        assertThat(jdbc.queryForObject("SELECT categoria FROM productos WHERE url = ?", String.class, REMERA)).isEqualTo("Pantalón");
        assertThat(slugDe(REMERA)).isEqualTo("pantalon/compresion");
    }

    @Test
    @DisplayName("a batch of normalisations rewrites categoria and sub and the segment follows both")
    void actualizarNormalizaciones() {
        upsertNuevo(producto(REMERA, "Remera", "compresión", "indumentaria", null));

        assertThat(TestDatabaseServices.productos(dataSource()).actualizarNormalizaciones(List.of(
                new Normalizacion(REMERA, "Remera", null, "unisex", null, "oversize", "indumentaria"))))
                .containsExactly(REMERA);

        assertThat(slugDe(REMERA)).isEqualTo("remera/oversize");
    }

    @Test
    @DisplayName("writing the attributes of a product re-derives its capacity bucket")
    void atributosReasignanLaCapacidad() {
        upsertNuevo(producto(SSD_1TB, "Almacenamiento", "nvme", "tecnologia", null));
        assertThat(slugDe(SSD_1TB)).isEqualTo("almacenamiento/nvme");

        new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()))
                .guardar(List.of(new AtributosDeProducto(SSD_1TB, new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME))));

        assertThat(slugDe(SSD_1TB)).isEqualTo("almacenamiento/nvme/1tb");
    }

    @Test
    @DisplayName("a capacity that is no bucket is dropped, the product keeps the sub node")
    void capacidadDesconocida() {
        Integer id = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'ddr5', '999gb')", Integer.class);

        assertThat(jdbc.queryForObject("SELECT slug FROM segmento WHERE id = ?", String.class, id)).isEqualTo("ram/ddr5");
    }

    @Test
    @DisplayName("a blank category is no segment, and the function is idempotent")
    void funcionesDeBorde() {
        assertThat(jdbc.queryForObject("SELECT segmento_asegurar(NULL, 'ddr5', NULL)", Integer.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT segmento_asegurar('  ', NULL, NULL)", Integer.class)).isNull();
        Integer a = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'ddr5', '16gb')", Integer.class);
        Integer b = jdbc.queryForObject("SELECT segmento_asegurar('RAM', ' ddr5 ', '16gb')", Integer.class);
        assertThat(b).isEqualTo(a);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM segmento", Integer.class)).isEqualTo(3);
    }

    @Test
    @DisplayName("a sub whose slug collides with another sub keeps the product on the category node, not on no segment")
    void colisionDeSlugConservaElPadre() {
        Integer raiz = jdbc.queryForObject("SELECT segmento_asegurar('RAM', NULL, NULL)", Integer.class);
        Integer primera = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'Gamer', '16gb')", Integer.class);
        assertThat(jdbc.queryForObject("SELECT slug FROM segmento WHERE id = ?", String.class, primera)).isEqualTo("ram/gamer/16gb");

        Integer colisionada = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'gamer', '16gb')", Integer.class);

        assertThat(colisionada).isNotNull().isEqualTo(raiz);
    }

    @Test
    @DisplayName("a capacity slug that collides keeps the product on its sub node")
    void colisionDeCapacidadConservaLaSub() {
        Integer sub = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'ddr5', NULL)", Integer.class);
        jdbc.update("INSERT INTO segmento (categoria, sub, capacidad, padre_id, slug, etiqueta) "
                + "VALUES ('RAM', NULL, '16gb', ?, 'ram/ddr5/16gb', 'ocupa el slug')", jdbc.queryForObject(
                "SELECT id FROM segmento WHERE slug = 'ram'", Integer.class));

        Integer id = jdbc.queryForObject("SELECT segmento_asegurar('RAM', 'ddr5', '16gb')", Integer.class);

        assertThat(id).isNotNull().isEqualTo(sub);
    }
}

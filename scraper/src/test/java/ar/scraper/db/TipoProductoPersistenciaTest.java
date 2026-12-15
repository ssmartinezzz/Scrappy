package ar.scraper.db;

import ar.scraper.catalog.Normalizacion;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.tipoproducto.RegistroDeResolutoresDeTipo;
import ar.scraper.tipoproducto.ReposicionDeTipos;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("TipoProducto")
@DisplayName("tipo_producto — the same item shares one row across stores, written with the product")
class TipoProductoPersistenciaTest extends PostgresTestBase {

    private static final String VENEX = "Venex";
    private static final String ALMACENAMIENTO = "Almacenamiento";
    private static final String NV3_VENEX = "https://tipo.test/venex/nv3-1tb";
    private static final String NV3_FULL = "https://tipo.test/fullh4rd/nv3-1tb";
    private static final String NV3_ONCITY = "https://tipo.test/oncity/nv3-1tb";
    private static final String NV3_2TB = "https://tipo.test/venex/nv3-2tb";
    private static final String NOMBRE_VENEX = "Disco sólido SSD Kingston NV3 1TB M.2 NVMe PCIe 4.0 6000MB/s";
    private static final String NOMBRE_FULL = "HD SSD 1TB KINGSTON SNVS NV3 M.2 NVME GEN4 6000MB/S 2280";
    private static final String NOMBRE_ONCITY = "Disco Ssd M.2 Kingston Snv3s 1000gb Nvme Pcie 4.0";
    private static final String NOMBRE_SIN_MARCA = "Disco SSD 1TB M.2 NVMe";
    private static final String CLAVE_NV3 = "kingston|nv3|1000gb|ssd||m2|";
    private static final String SELECT_TIPO = "SELECT tipo_producto_id FROM productos WHERE url = ?";
    private static final String COUNT_TIPOS = "SELECT count(*) FROM tipo_producto";

    private DatabaseService db;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        jdbc = new JdbcTemplate(dataSource());
    }

    private static Product producto(String url, String sitio, String nombre, String categoria) {
        return Product.builder()
                .sitio(sitio).nombre(nombre).precio(100000.0).url(url)
                .imagenUrl("http://img.example/x.jpg").categoria(categoria).genero("unisex")
                .talles(List.of()).ml(Product.MlScore.EMPTY).rubro("tecnologia")
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria("nvme").visual(Product.VisualAttrs.EMPTY)
                .build();
    }

    private void upsertNuevo(Product... productos) {
        assertThat(db.upsertProductos(List.of(productos)).nuevos()).isEqualTo(productos.length);
    }

    private Integer tipoDe(String url) {
        return jdbc.queryForObject(SELECT_TIPO, Integer.class, url);
    }

    private int cantidadDeTipos() {
        return jdbc.queryForObject(COUNT_TIPOS, Integer.class);
    }

    private void tresTiendas() {
        upsertNuevo(producto(NV3_VENEX, VENEX, NOMBRE_VENEX, ALMACENAMIENTO),
                producto(NV3_FULL, "Fullh4rd", NOMBRE_FULL, ALMACENAMIENTO),
                producto(NV3_ONCITY, "Oncity", NOMBRE_ONCITY, ALMACENAMIENTO));
    }

    @Test
    @DisplayName("three stores selling the same SSD point at one tipo_producto row with its key and label")
    void tresTiendasUnaEntidad() {
        tresTiendas();

        assertThat(tipoDe(NV3_VENEX)).isNotNull().isEqualTo(tipoDe(NV3_FULL)).isEqualTo(tipoDe(NV3_ONCITY));
        assertThat(cantidadDeTipos()).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT categoria, marca, modelo, clave FROM tipo_producto"))
                .containsEntry("categoria", ALMACENAMIENTO).containsEntry("marca", "Kingston")
                .containsEntry("modelo", "nv3").containsEntry("clave", CLAVE_NV3);
    }

    @Test
    @DisplayName("another capacity of the same model is another entity")
    void otraCapacidadOtraEntidad() {
        tresTiendas();
        upsertNuevo(producto(NV3_2TB, VENEX, "Disco sólido SSD Kingston NV3 2TB M.2 NVMe PCIe 4.0", ALMACENAMIENTO));

        assertThat(tipoDe(NV3_2TB)).isNotEqualTo(tipoDe(NV3_VENEX));
        assertThat(cantidadDeTipos()).isEqualTo(2);
    }

    @Test
    @DisplayName("a second upsert of the same rows creates no entity and keeps every id")
    void segundoUpsertNoCreaNada() {
        tresTiendas();
        Integer id = tipoDe(NV3_VENEX);

        assertThat(db.upsertProductos(List.of(producto(NV3_VENEX, VENEX, NOMBRE_VENEX, ALMACENAMIENTO),
                producto(NV3_FULL, "Fullh4rd", NOMBRE_FULL, ALMACENAMIENTO))).nuevos()).isZero();

        assertThat(cantidadDeTipos()).isEqualTo(1);
        assertThat(tipoDe(NV3_VENEX)).isEqualTo(id);
        assertThat(tipoDe(NV3_FULL)).isEqualTo(id);
    }

    @Test
    @DisplayName("a name that loses a required part goes back to NULL and the entity row stays for the other stores")
    void claveQueDesaparece() {
        tresTiendas();

        db.upsertProductos(List.of(producto(NV3_VENEX, VENEX, NOMBRE_SIN_MARCA, ALMACENAMIENTO)));

        assertThat(tipoDe(NV3_VENEX)).isNull();
        assertThat(tipoDe(NV3_FULL)).isNotNull();
        assertThat(cantidadDeTipos()).isEqualTo(1);
    }

    @Test
    @DisplayName("a locked product keeps its entity when the scraper sends another name")
    void productoBloqueado() {
        tresTiendas();
        Integer antes = tipoDe(NV3_VENEX);
        jdbc.update("UPDATE productos SET bloqueado_por = 'local', bloqueado_at = now() WHERE url = ?", NV3_VENEX);

        db.upsertProductos(List.of(producto(NV3_VENEX, VENEX, "Disco sólido SSD Kingston NV3 2TB M.2 NVMe", ALMACENAMIENTO)));

        assertThat(tipoDe(NV3_VENEX)).isEqualTo(antes);
        assertThat(cantidadDeTipos()).isEqualTo(2);
    }

    @Test
    @DisplayName("a category without a resolver gets no entity")
    void categoriaSinResolutor() {
        upsertNuevo(producto("https://tipo.test/remera", VENEX, "Remera Nike Dri-Fit", "Remera"));

        assertThat(tipoDe("https://tipo.test/remera")).isNull();
        assertThat(cantidadDeTipos()).isZero();
    }

    @Test
    @DisplayName("two upserts racing for the same key end with one row and the same id")
    void creacionConcurrente() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> ids = new ArrayList<>();
            IntStream.range(0, 8).forEach(i -> ids.add(pool.submit(() -> jdbc.queryForObject(
                    "SELECT tipo_producto_asegurar('Almacenamiento', 'kingston', 'nv3', 'clave|concurrente', 'Kingston NV3')",
                    Integer.class))));
            List<Integer> resultados = new ArrayList<>();
            for (Future<Integer> f : ids) resultados.add(f.get());

            assertThat(resultados).doesNotContainNull().containsOnly(resultados.get(0));
            assertThat(jdbc.queryForObject("SELECT count(*) FROM tipo_producto WHERE clave = 'clave|concurrente'",
                    Integer.class)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("an unknown category or a blank key returns NULL instead of aborting the batch")
    void asegurarRechazaLoInvalido() {
        assertThat(jdbc.queryForObject("SELECT tipo_producto_asegurar('No existe', 'x', 'y', 'clave', 'Etiqueta')",
                Integer.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT tipo_producto_asegurar('Almacenamiento', 'x', 'y', '  ', 'Etiqueta')",
                Integer.class)).isNull();
        assertThat(cantidadDeTipos()).isZero();
    }

    @Test
    @DisplayName("a category rewritten by plain SQL clears the entity instead of leaving a stale one")
    void triggerLimpiaLaEntidad() {
        tresTiendas();

        jdbc.update("UPDATE productos SET categoria = 'RAM' WHERE url = ?", NV3_VENEX);

        assertThat(tipoDe(NV3_VENEX)).isNull();
        assertThat(tipoDe(NV3_FULL)).isNotNull();
    }

    @Test
    @DisplayName("actualizarCategoria recomputes the entity for the new category in the same transaction")
    void actualizarCategoria() {
        tresTiendas();

        db.actualizarCategoria(NV3_VENEX, "RAM");

        assertThat(tipoDe(NV3_VENEX)).isNull();
        db.actualizarCategoria(NV3_VENEX, ALMACENAMIENTO);
        assertThat(tipoDe(NV3_VENEX)).isEqualTo(tipoDe(NV3_FULL));
    }

    @Test
    @DisplayName("a normalisation batch that moves a product into a family gives it its entity")
    void actualizarNormalizaciones() {
        upsertNuevo(producto("https://tipo.test/ram", VENEX,
                "Memoria RAM Kingston Fury Beast DDR4 16GB 3200MHz Black RGB CL16", "Otros"));
        assertThat(tipoDe("https://tipo.test/ram")).isNull();

        TestDatabaseServices.productos(dataSource()).actualizarNormalizaciones(List.of(
                new Normalizacion("https://tipo.test/ram", "RAM", null, "unisex", null, null, "tecnologia")));

        assertThat(tipoDe("https://tipo.test/ram")).isNotNull();
        assertThat(jdbc.queryForObject("SELECT t.categoria FROM tipo_producto t JOIN productos p ON p.tipo_producto_id = t.id "
                + "WHERE p.url = ?", String.class, "https://tipo.test/ram")).isEqualTo("RAM");
    }

    @Test
    @DisplayName("the backfill fills rows that have no entity, a second run writes nothing, and a wrong id is corrected")
    void reposicionEsIdempotente() {
        tresTiendas();
        jdbc.update("UPDATE productos SET tipo_producto_id = NULL");
        jdbc.update("DELETE FROM tipo_producto");
        ReposicionDeTipos reposicion = new ReposicionDeTipos(
                new TiposRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource())),
                RegistroDeResolutoresDeTipo.porDefecto());

        assertThat(reposicion.reponer()).isEqualTo(3);
        assertThat(reposicion.reponer()).isZero();

        assertThat(tipoDe(NV3_VENEX)).isNotNull().isEqualTo(tipoDe(NV3_FULL)).isEqualTo(tipoDe(NV3_ONCITY));
        assertThat(cantidadDeTipos()).isEqualTo(1);

        jdbc.update("UPDATE tipo_producto SET clave = 'a mano'");
        assertThat(reposicion.reponer()).isEqualTo(3);
        assertThat(reposicion.reponer()).isZero();
    }
}

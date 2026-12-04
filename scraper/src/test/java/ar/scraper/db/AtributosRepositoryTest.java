package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.PersistenciaException;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AtributosRepository — one table per family, sentinels stored as NULL, rows follow the product's categoria")
class AtributosRepositoryTest extends PostgresTestBase {

    private AtributosRepository repository;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        repository = new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()));
        jdbc = new JdbcTemplate(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private String producto(String slug, String categoria) {
        return producto(slug, categoria, true);
    }

    private String producto(String slug, String categoria, boolean activo) {
        String url = "https://atributos-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'tecnologia', ?, ?)", url, "Producto " + slug, categoria, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        int escritas = repository.guardar(List.of(new AtributosDeProducto(url, atributos)));
        assertThat(escritas).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    private long filas(String tabla, String url) {
        return jdbc.queryForObject("SELECT count(*) FROM " + tabla + " WHERE url = ?", Long.class, url);
    }

    @Test
    @DisplayName("an empty batch is a no-op")
    void loteVacio() {
        assertThat(repository.guardar(List.of())).isZero();
        assertThat(repository.guardar(null)).isZero();
    }

    @Test
    @DisplayName("a CPU round-trips every field, including the ones the old table never persisted")
    void cpu() {
        String url = producto("cpu", "CPU");
        AtributosCpu cpu = new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "ryzen 7 9700x", 1200, 900);

        assertThat(guardarYLeer(url, cpu)).isEqualTo(cpu);
    }

    @Test
    @DisplayName("a motherboard keeps wifi=false as an affirmed false and accepts the sockets V152 added")
    void motherboard() {
        String url = producto("mother", "Motherboard");
        AtributosMotherboard mother = new AtributosMotherboard("LGA1200", "DDR4", "ATX", "INTEL", 2, false, 2020);

        assertThat(guardarYLeer(url, mother)).isEqualTo(mother);
        assertThat(jdbc.queryForObject("SELECT wifi FROM producto_attr_motherboard WHERE url = ?",
                Boolean.class, url)).isFalse();
    }

    @Test
    @DisplayName("RAM, GPU, PSU, case, storage and mini PC round-trip")
    void restoDeFamilias() {
        List<Atributos> casos = List.of(
                new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 30),
                new AtributosGpu("NVIDIA", Gama.MEDIA, 4, 8, 60, "rtx 4060", 1500),
                new AtributosFuente(750, Certificacion.GOLD),
                new AtributosGabinete("ATX", TamanioGabinete.MID),
                new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME),
                new AtributosMiniPc(Gama.BAJA, "INTEL", 5, 16));
        List<String> categorias = List.of("RAM", "GPU", "Fuente", "Gabinete", "Almacenamiento", "Mini PC");
        for (int i = 0; i < casos.size(); i++) {
            String url = producto("familia-" + i, categorias.get(i));

            assertThat(guardarYLeer(url, casos.get(i))).as(categorias.get(i)).isEqualTo(casos.get(i));
        }
    }

    @Test
    @DisplayName("a cooler round-trips its air/liquid facts and every supported socket, in name order")
    void cooler() {
        String url = producto("cooler", "Cooler");
        AtributosCooler cooler = new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.DOBLE_TORRE, 7,
                List.of("AM3", "AM4", "LGA1151", "LGA1700"));

        assertThat(guardarYLeer(url, cooler)).isEqualTo(cooler);
    }

    @Test
    @DisplayName("saving a cooler again replaces its sockets instead of accumulating them")
    void coolerReemplazaSockets() {
        String url = producto("cooler-reemplazo", "Cooler");
        guardarYLeer(url, new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4, List.of("AM4", "AM5")));

        AtributosCooler segundo = new AtributosCooler(TipoCooler.LIQUIDO, 360, ClaseDisipador.DESCONOCIDA, 0,
                List.of("LGA1700"));

        assertThat(guardarYLeer(url, segundo)).isEqualTo(segundo);
        assertThat(filas("producto_attr_cooler_socket", url)).isEqualTo(1);
    }

    @Test
    @DisplayName("every abstention sentinel is stored as NULL and read back as the same sentinel")
    void centinelasSonNull() {
        String url = producto("vacio", "CPU");
        AtributosCpu vacio = new AtributosCpu("", Gama.DESCONOCIDA, 0, "", 0, "", 0, 0);

        assertThat(guardarYLeer(url, vacio)).isEqualTo(vacio);

        Map<String, Object> fila = jdbc.queryForMap("SELECT * FROM producto_attr_cpu WHERE url = ?", url);
        for (String columna : List.of("socket_id", "gama_id", "marca_chip_id", "generacion", "nivel", "modelo",
                "rendimiento", "rendimiento_gaming")) {
            assertThat(fila.get(columna)).as(columna).isNull();
        }
    }

    @Test
    @DisplayName("saving the same product twice updates the row")
    void upsertActualiza() {
        String url = producto("upsert", "Fuente");
        guardarYLeer(url, new AtributosFuente(500, Certificacion.BRONZE));

        AtributosFuente nueva = new AtributosFuente(850, Certificacion.PLATINUM);

        assertThat(guardarYLeer(url, nueva)).isEqualTo(nueva);
        assertThat(filas("producto_attr_fuente", url)).isEqualTo(1);
    }

    @Test
    @DisplayName("a url that is not in productos writes nothing and does not poison the batch")
    void urlInexistente() {
        String existente = producto("existente", "Fuente");

        int escritas = repository.guardar(List.of(
                new AtributosDeProducto("https://atributos-repo.test/no-existe", new AtributosFuente(500, Certificacion.NINGUNA)),
                new AtributosDeProducto(existente, new AtributosFuente(600, Certificacion.NINGUNA))));

        assertThat(escritas).isEqualTo(1);
        assertThat(filas("producto_attr_fuente", existente)).isEqualTo(1);
    }

    @Test
    @DisplayName("when a product changes categoria, the rows of its previous family are removed")
    void cambioDeCategoriaLimpiaLaFamiliaAnterior() {
        String url = producto("cambia", "CPU");
        guardarYLeer(url, new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "", 0, 0));
        jdbc.update("UPDATE productos SET categoria = 'Cooler' WHERE url = ?", url);

        guardarYLeer(url, new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4, List.of("AM5")));

        assertThat(filas("producto_attr_cpu", url)).isZero();
        assertThat(filas("producto_attr_cooler", url)).isEqualTo(1);
    }

    @Test
    @DisplayName("a product that left every covered categoria loses its attribute row on the next save")
    void salirDeLasFamiliasLimpia() {
        String url = producto("sale", "GPU");
        String otro = producto("otro", "Fuente");
        guardarYLeer(url, new AtributosGpu("AMD", Gama.BAJA, 0, 8, 0, "", 0));
        jdbc.update("UPDATE productos SET categoria = 'Monitor' WHERE url = ?", url);

        guardarYLeer(otro, new AtributosFuente(500, Certificacion.NINGUNA));

        assertThat(filas("producto_attr_gpu", url)).isZero();
    }

    @Test
    @DisplayName("a value that breaks a CHECK aborts the whole save and is reported, not swallowed")
    void errorSeReportaYNoDejaMedioGuardado() {
        String bueno = producto("bueno", "Fuente");
        String malo = producto("malo", "GPU");

        assertThatThrownBy(() -> repository.guardar(List.of(
                new AtributosDeProducto(bueno, new AtributosFuente(500, Certificacion.NINGUNA)),
                new AtributosDeProducto(malo, new AtributosGpu("AMD", Gama.BAJA, 0, 8, -5, "", 0)))))
                .isInstanceOf(PersistenciaException.class);

        assertThat(filas("producto_attr_fuente", bueno)).isZero();
        assertThat(filas("producto_attr_gpu", malo)).isZero();
    }

    @Test
    @DisplayName("SinAtributos is not persisted")
    void sinAtributosNoSeGuarda() {
        String url = producto("sin", "CPU");

        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, SinAtributos.INSTANCIA)))).isZero();
    }

    @Test
    @DisplayName("what the extractor emits is what is read back, so a second renormalizar has nothing to write (Xeon socket, DDR2)")
    void extraidoYLeidoCoinciden() {
        ExtractorDeAtributosTecnologia extractor = new ExtractorDeAtributosTecnologia();
        List<String[]> casos = List.of(
                new String[]{"Procesador Intel Xeon E5-2699 V3 Oem", "CPU"},
                new String[]{"Memoria RAM Kimota DDR2 2GB 800MHz", "RAM"});
        for (String[] caso : casos) {
            String url = producto("extraido-" + caso[1], caso[1]);
            Product p = Product.builder().sitio("Sitio").nombre(caso[0]).precio(1).url(url).categoria(caso[1]).build();
            Atributos extraidos = extractor.extraer(p);

            Atributos leidos = guardarYLeer(url, extraidos);

            assertThat(leidos).as(caso[0]).isEqualTo(extraidos);
            assertThat(extractor.extraer(p)).as(caso[0] + " renormalizar finds nothing to write").isEqualTo(leidos);
        }
    }

    @Test
    @DisplayName("productosSinAtributos lists active covered products without a row, honouring the limit")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "CPU");
        String sinFila = producto("sin-fila", "RAM");
        producto("inactivo", "RAM", false);
        producto("no-cubierto", "Monitor");
        guardarYLeer(conFila, new AtributosCpu("AM4", Gama.MEDIA, 5, "AMD", 5, "", 0, 0));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactly(sinFila);
        assertThat(faltantes.get(0).categoria()).isEqualTo("RAM");
        assertThat(faltantes.get(0).nombre()).isEqualTo("Producto sin-fila");

        producto("otra-ram", "RAM");
        assertThat(repository.productosSinAtributos(1)).hasSize(1);
    }

    @Test
    @DisplayName("loading a batch of urls returns each product's own family and leaves the rest absent")
    void cargaPorLote() {
        String cpu = producto("lote-cpu", "CPU");
        String ram = producto("lote-ram", "RAM");
        String libre = producto("lote-libre", "Monitor");
        AtributosCpu c = new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "", 0, 0);
        AtributosRam r = new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 0);
        repository.guardar(List.of(new AtributosDeProducto(cpu, c), new AtributosDeProducto(ram, r)));

        Map<String, Atributos> cargados = AtributosSql.cargar(jdbc, List.of(cpu, ram, libre));

        assertThat(cargados).containsOnlyKeys(cpu, ram).containsEntry(cpu, c).containsEntry(ram, r);
        assertThat(AtributosSql.cargar(jdbc, List.of())).isEmpty();
        assertThat(AtributosSql.cargar(jdbc, null)).containsOnlyKeys(cpu, ram);
    }

    @Test
    @DisplayName("loading by categorias returns the same attributes as loading every family")
    void cargaPorCategorias() {
        String cpu = producto("cat-cpu", "CPU");
        String ram = producto("cat-ram", "RAM");
        String cooler = producto("cat-cooler", "Cooler");
        AtributosCpu c = new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "", 0, 0);
        AtributosRam r = new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 0);
        AtributosCooler k = new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4, List.of("AM5"));
        repository.guardar(List.of(new AtributosDeProducto(cpu, c), new AtributosDeProducto(ram, r),
                new AtributosDeProducto(cooler, k)));
        List<String> urls = List.of(cpu, ram, cooler);

        Map<String, Atributos> filtrado = AtributosSql.cargar(jdbc, urls, List.of("CPU", "RAM", "Cooler"));

        assertThat(filtrado).isEqualTo(AtributosSql.cargar(jdbc, urls))
                .containsEntry(cpu, c).containsEntry(ram, r).containsEntry(cooler, k);
        assertThat(AtributosSql.cargar(jdbc, null, List.of("CPU", "RAM", "Cooler")))
                .containsEntry(cooler, k);
        assertThat(AtributosSql.cargar(jdbc, urls, List.of())).isEmpty();
    }

    @Test
    @DisplayName("loading by categorias queries only the families that match")
    void cargaPorCategoriasConsultaSoloSusFamilias() {
        String cpu = producto("sel-cpu", "CPU");
        repository.guardar(List.of(new AtributosDeProducto(cpu, new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "", 0, 0))));
        List<String> consultas = new java.util.ArrayList<>();
        JdbcTemplate espia = new JdbcTemplate(dataSource()) {
            @Override
            public void query(String sql, org.springframework.jdbc.core.PreparedStatementSetter pss,
                              org.springframework.jdbc.core.RowCallbackHandler rch) {
                consultas.add(sql);
                super.query(sql, pss, rch);
            }
        };

        AtributosSql.cargar(espia, List.of(cpu), List.of("CPU"));

        assertThat(consultas).hasSize(1).allMatch(q -> q.contains("producto_attr_cpu"));
    }

    @Test
    @DisplayName("deleting the product cascades its attribute row and its cooler sockets")
    void cascada() {
        String url = producto("cascada", "Cooler");
        guardarYLeer(url, new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4, List.of("AM4")));

        jdbc.update("DELETE FROM productos WHERE url = ?", url);

        assertThat(filas("producto_attr_cooler", url)).isZero();
        assertThat(filas("producto_attr_cooler_socket", url)).isZero();
    }
}

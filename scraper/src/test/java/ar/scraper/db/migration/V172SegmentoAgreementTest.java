package ar.scraper.db.migration;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.catalog.AtributosPort;
import ar.scraper.db.TestDatabaseServices;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.pcs.capacidad.NivelCapacidad;
import ar.scraper.segmento.SegmentoResolver;
import ar.scraper.segmento.SegmentoResolver.Hoja;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Segmento")
@DisplayName("V172 — el backfill SQL y SegmentoResolver asignan la misma hoja")
class V172SegmentoAgreementTest extends PostgresTestBase {

    private static final List<String> CATEGORIAS_CON_CUBETAS = List.of("RAM", "GPU", "Almacenamiento", "Fuente", "Cooler");
    private static final ExtractorDeAtributosTecnologia EXTRACTOR = new ExtractorDeAtributosTecnologia();
    private static final SegmentoResolver RESOLVER = SegmentoResolver.porDefecto();
    private static final CatalogoDeCapacidades CAPACIDADES = CatalogoDeCapacidades.porDefecto();

    private JdbcTemplate jdbc;
    private AtributosPort atributos;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource());
        atributos = TestDatabaseServices.atributos(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private static String leer(String recurso) {
        try (InputStream in = V172SegmentoAgreementTest.class.getResourceAsStream(recurso)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Fila(String categoria, String sub, String nombre) {}

    private static List<Fila> fixture() {
        List<Fila> filas = new ArrayList<>();
        for (String linea : leer("/v172/productos-segmento.tsv").split("\n")) {
            if (linea.isBlank()) continue;
            String[] c = linea.split("\t", -1);
            filas.add(new Fila(c[0], c[1], c[2]));
        }
        return filas;
    }

    private void insertar(String url, Fila fila, String rubro) {
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES (?, 'Sitio', ?, 1000, ?, ?, ?)",
                url, fila.nombre(), rubro, fila.categoria(), fila.sub().isEmpty() ? null : fila.sub());
    }

    private Map<String, String> chips() {
        Map<String, String> chips = new HashMap<>();
        jdbc.query("SELECT categoria, sub_categoria, etiqueta FROM sub_categoria_chip",
                rs -> { chips.put(rs.getString(1) + "|" + rs.getString(2), rs.getString(3)); });
        return chips;
    }

    private int backfill() {
        return jdbc.update(leer("/db/migration/V172__segmento_backfill.sql").replaceAll("(?m)^--.*$", ""));
    }

    private static Product producto(String url, Fila fila) {
        return Product.builder().sitio("Sitio").nombre(fila.nombre()).url(url).categoria(fila.categoria())
                .subCategoria(fila.sub()).build();
    }

    @Test
    @DisplayName("over realistic names and specs, the backfill leaf is the resolver's leaf, label included, and a second run changes nothing")
    void mismaHojaQueElResolver() {
        List<Fila> filas = fixture();
        List<Product> productos = new ArrayList<>();
        List<AtributosDeProducto> aGuardar = new ArrayList<>();
        for (int i = 0; i < filas.size(); i++) {
            String url = "https://v172.test/p" + i;
            Fila fila = filas.get(i);
            insertar(url, fila, "tecnologia");
            Product sinAtributos = producto(url, fila);
            Atributos extraidos = ExtractorDeAtributosTecnologia.CATEGORIAS.contains(fila.categoria())
                    ? EXTRACTOR.extraer(sinAtributos) : null;
            productos.add(sinAtributos.toBuilder().atributos(extraidos).build());
            if (extraidos != null) aGuardar.add(new AtributosDeProducto(url, extraidos));
        }
        atributos.guardar(aGuardar);
        jdbc.update("UPDATE productos SET segmento_id = NULL");

        assertThat(backfill()).isEqualTo(filas.size());

        Map<String, String> chips = chips();
        int conCapacidad = 0;
        for (Product p : productos) {
            Hoja hoja = RESOLVER.resolver(p).orElseThrow();
            Map<String, Object> sql = jdbc.queryForMap("SELECT s.slug, s.etiqueta FROM productos x JOIN segmento s ON s.id = x.segmento_id WHERE x.url = ?", p.url());
            assertThat(sql.get("slug")).as(p.nombre()).isEqualTo(hoja.slug());
            assertThat(sql.get("etiqueta")).as(p.nombre())
                    .isEqualTo(hoja.etiqueta(sub -> chips.getOrDefault(hoja.categoria() + "|" + sub, sub)));
            if (hoja.capacidad() != null) conCapacidad++;
        }
        assertThat(conCapacidad).as("the fixture exercises the capacity buckets, not only the sub nodes").isGreaterThan(40);
        assertThat(productos.stream().map(p -> RESOLVER.resolver(p).orElseThrow()).filter(h -> h.capacidad() == null
                && CATEGORIAS_CON_CUBETAS.contains(h.categoria())).count())
                .as("and the rows whose capacity falls outside every bucket or is missing").isGreaterThan(3);

        assertThat(backfill()).as("a second run finds every row on its leaf").isZero();
    }

    @Test
    @DisplayName("segmento_cubeta holds exactly the buckets of pcs/capacidad: same slugs, labels and order, same bucket for every value")
    void cubetasIguales() {
        for (String categoria : CATEGORIAS_CON_CUBETAS) {
            NivelCapacidad nivel = CAPACIDADES.de(categoria).orElseThrow();
            List<NivelCapacidad.Cubeta> java = nivel.cubetas();
            List<Map<String, Object>> sql = jdbc.queryForList(
                    "SELECT slug, etiqueta FROM segmento_cubeta WHERE categoria = ? ORDER BY orden", categoria);
            assertThat(sql).as(categoria).hasSize(java.size());
            for (int i = 0; i < java.size(); i++) {
                assertThat(sql.get(i).get("slug")).as(categoria).isEqualTo(java.get(i).slug());
                assertThat(sql.get(i).get("etiqueta")).as(categoria).isEqualTo(java.get(i).label());
            }
            jdbc.query("SELECT v, (SELECT slug FROM segmento_cubeta c WHERE c.categoria = ? "
                            + "AND v BETWEEN c.min_valor AND COALESCE(c.max_valor, 2147483647)) "
                            + "FROM (SELECT generate_series(-1, 12000) AS v UNION ALL SELECT 2147483647) t",
                    rs -> {
                        int v = rs.getInt(1);
                        assertThat(Optional.ofNullable(rs.getString(2))).as("%s %d", categoria, v)
                                .isEqualTo(nivel.cubetaDe(v).map(NivelCapacidad.Cubeta::slug));
                    }, categoria);
        }
    }

    @Test
    @DisplayName("every bucket edge, read from the producto_attr_* row of a product, resolves to the same slug as the resolver")
    void bordesDeCadaCubeta() {
        List<AtributosDeProducto> aGuardar = new ArrayList<>();
        List<Product> productos = new ArrayList<>();
        int n = 0;
        for (String categoria : CATEGORIAS_CON_CUBETAS) {
            List<Integer> bordes = new ArrayList<>(List.of(0, 1));
            jdbc.query("SELECT min_valor, max_valor FROM segmento_cubeta WHERE categoria = ?", rs -> {
                int min = rs.getInt(1);
                bordes.add(min - 1);
                bordes.add(min);
                int max = rs.getInt(2);
                if (!rs.wasNull()) {
                    bordes.add(max);
                    bordes.add(max + 1);
                }
            }, categoria);
            bordes.add(200000);
            for (int valor : bordes.stream().distinct().filter(v -> v >= 0).toList()) {
                String url = "https://v172.test/borde" + n++;
                Fila fila = new Fila(categoria, "", categoria + " " + valor);
                insertar(url, fila, "tecnologia");
                Atributos a = switch (categoria) {
                    case "RAM" -> new AtributosRam("DDR4", valor, "DIMM", 3200, 1, 16);
                    case "GPU" -> new AtributosGpu("NVIDIA", Gama.MEDIA, 40, valor, 60, "RTX");
                    case "Almacenamiento" -> new AtributosAlmacenamiento(valor, TipoAlmacenamiento.SSD);
                    case "Fuente" -> new AtributosFuente(valor, Certificacion.BRONZE);
                    default -> new AtributosCooler(TipoCooler.LIQUIDO, valor, ClaseDisipador.DESCONOCIDA, 0, List.of());
                };
                aGuardar.add(new AtributosDeProducto(url, a));
                productos.add(producto(url, fila).toBuilder().atributos(a).build());
            }
        }
        atributos.guardar(aGuardar);
        jdbc.update("UPDATE productos SET segmento_id = NULL");

        backfill();

        assertThat(productos.size()).isGreaterThan(60);
        for (Product p : productos) {
            String sql = jdbc.queryForObject("SELECT s.slug FROM productos x JOIN segmento s ON s.id = x.segmento_id WHERE x.url = ?", String.class, p.url());
            assertThat(sql).as(p.nombre()).isEqualTo(RESOLVER.resolver(p).orElseThrow().slug());
        }
    }

    @Test
    @DisplayName("the SQL slug function and SegmentoResolver.slugDe agree on the whole sub vocabulary and on every category")
    void slugsIguales() {
        List<String> textos = new ArrayList<>(jdbc.queryForList("SELECT nombre FROM sub_categoria", String.class));
        textos.addAll(jdbc.queryForList("SELECT nombre FROM categoria", String.class));
        textos.addAll(List.of("ÁÉÍÓÚ Ñandú", "  espacios  y--guiones ", "Ç à ü"));
        assertThat(textos.size()).isGreaterThan(400);
        for (String texto : textos) {
            assertThat(jdbc.queryForObject("SELECT segmento_slug(?)", String.class, texto)).as(texto)
                    .isEqualTo(SegmentoResolver.slugDe(texto));
        }
    }

    @Test
    @DisplayName("the documented rollbacks of V172 and V171 leave no segment table, column, trigger or function behind")
    void rollback() throws Exception {
        try (var c = dataSource().getConnection(); var st = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) "
                        + "VALUES ('https://v172.test/rb', 'Sitio', 'SSD 1TB NVMe', 1000, 'tecnologia', 'Almacenamiento', 'nvme')");
                st.execute("SELECT segmento_asegurar('Almacenamiento', 'nvme', '1tb')");

                st.execute(DocumentedRollback.sqlWithNewer("V171"));

                assertThat(unico(st, "SELECT count(*) FROM information_schema.columns WHERE table_name = 'productos' AND column_name = 'segmento_id'")).isEqualTo("0");
                assertThat(unico(st, "SELECT count(*) FROM information_schema.tables WHERE table_name IN ('segmento', 'segmento_cubeta')")).isEqualTo("0");
                assertThat(unico(st, "SELECT count(*) FROM pg_proc WHERE proname LIKE 'segmento%' OR proname = 'productos_segmento_sincronizar'")).isEqualTo("0");
                assertThat(unico(st, "SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_productos_segmento'")).isEqualTo("0");
            } finally {
                c.rollback();
            }
        }
    }

    private static String unico(java.sql.Statement st, String sql) throws Exception {
        try (var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }
}

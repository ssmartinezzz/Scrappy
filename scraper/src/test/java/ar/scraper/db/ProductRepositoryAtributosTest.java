package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogQueryPort;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.model.Product;
import ar.scraper.web.dto.CatalogoDtos;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Product loading — attributes attach from the per-family tables, one batched query per family")
class ProductRepositoryAtributosTest extends PostgresTestBase {

    private static final AtributosFuente FUENTE = new AtributosFuente(750, Certificacion.GOLD);
    private static final AtributosRam RAM = new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 30);

    private DatabaseService db;
    private JdbcTemplate jdbc;
    private String urlFuente;
    private String urlRam;
    private String urlSinFila;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        jdbc = new JdbcTemplate(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        urlFuente = producto("fuente", "Fuente");
        urlRam = producto("ram", "RAM");
        urlSinFila = producto("monitor", "Monitor");
        new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()))
                .guardar(List.of(new AtributosDeProducto(urlFuente, FUENTE), new AtributosDeProducto(urlRam, RAM)));
    }

    private String producto(String slug, String categoria) {
        String url = "https://producto-atributos.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) "
                + "VALUES (?, 'Sitio', ?, 1000, 'tecnologia', ?)", url, "Producto " + slug, categoria);
        return url;
    }

    private static Map<String, Product> porUrl(List<Product> productos) {
        return productos.stream().collect(Collectors.toMap(Product::url, Function.identity()));
    }

    @Test
    @DisplayName("cargarProductos attaches each product's attributes and leaves the rest without")
    void cargarProductos() {
        Map<String, Product> productos = porUrl(db.cargarProductos());

        assertThat(productos.get(urlFuente).atributos()).isEqualTo(FUENTE);
        assertThat(productos.get(urlRam).atributos()).isEqualTo(RAM);
        assertThat(productos.get(urlSinFila).atributos()).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("cargarProductosPorUrl attaches only for the urls asked")
    void cargarPorUrl() {
        Map<String, Product> productos = porUrl(db.cargarProductosPorUrl(List.of(urlFuente, urlSinFila)));

        assertThat(productos).containsOnlyKeys(urlFuente, urlSinFila);
        assertThat(productos.get(urlFuente).atributos()).isEqualTo(FUENTE);
        assertThat(productos.get(urlSinFila).atributos()).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("obtenerProducto attaches the attributes of a single product")
    void obtenerProducto() {
        assertThat(db.obtenerProducto(urlRam)).get().extracting(Product::atributos).isEqualTo(RAM);
        assertThat(db.obtenerProducto(urlSinFila)).get().extracting(Product::atributos)
                .isSameAs(SinAtributos.INSTANCIA);
        assertThat(db.obtenerProducto("https://producto-atributos.test/no-existe")).isEmpty();
    }

    @Test
    @DisplayName("a catalog page loads no attributes and serializes exactly like the full product")
    void paginaDelCatalogo() {
        SiteRegistry siteRegistry = new SiteRegistry(new JdbcSiteSource(TestTransactions.aware(dataSource())));
        CatalogQueryPort catalogo = new CatalogQueryRepository(TestTransactions.aware(dataSource()), siteRegistry);

        Map<String, Product> pagina = porUrl(catalogo.buscar(CatalogFilter.todo(), "nombre_asc", 1, 50).productos());

        for (String url : List.of(urlFuente, urlRam, urlSinFila)) {
            assertThat(pagina.get(url).atributos()).isSameAs(SinAtributos.INSTANCIA);
            Product completo = db.obtenerProducto(url).orElseThrow();
            ObjectMapper mapper = new ObjectMapper();
            JsonNode deLaPagina = mapper.valueToTree(
                    CatalogoDtos.ProductoRow.of(pagina.get(url), "", PoliticaStock.porDefecto(), List.of()));
            JsonNode delProducto = mapper.valueToTree(
                    CatalogoDtos.ProductoRow.of(completo, "", PoliticaStock.porDefecto(), List.of()));
            assertThat(deLaPagina).isEqualTo(delProducto);
        }
    }

    @Test
    @DisplayName("a catalog page issues no family attribute query")
    void paginaSinConsultasDeAtributos() {
        SiteRegistry siteRegistry = new SiteRegistry(new JdbcSiteSource(TestTransactions.aware(dataSource())));
        List<String> consultas = new java.util.concurrent.CopyOnWriteArrayList<>();
        javax.sql.DataSource original = TestTransactions.aware(dataSource());
        javax.sql.DataSource espia = (javax.sql.DataSource) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{javax.sql.DataSource.class},
                (proxy, metodo, args) -> {
                    try {
                        Object r = metodo.invoke(original, args);
                        return r instanceof java.sql.Connection c ? espiar(c, consultas) : r;
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        new CatalogQueryRepository(espia, siteRegistry).buscar(CatalogFilter.todo(), "nombre_asc", 1, 50);

        assertThat(consultas).isNotEmpty().noneMatch(q -> q.contains("producto_attr_"));
    }

    private static java.sql.Connection espiar(java.sql.Connection c, List<String> consultas) {
        return (java.sql.Connection) java.lang.reflect.Proxy.newProxyInstance(
                c.getClass().getClassLoader(), new Class<?>[]{java.sql.Connection.class},
                (proxy, metodo, args) -> {
                    if (args != null && args.length > 0 && args[0] instanceof String sql
                            && metodo.getName().startsWith("prepare")) consultas.add(sql);
                    try {
                        return metodo.invoke(c, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}

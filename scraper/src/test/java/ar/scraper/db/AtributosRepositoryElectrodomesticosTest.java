package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosTelevisor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — celular, televisor, heladera, lavarropas and electro: measures as columns, abstention as NULL")
class AtributosRepositoryElectrodomesticosTest extends PostgresTestBase {

    private AtributosRepository repository;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        repository = new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()));
        jdbc = new JdbcTemplate(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private String producto(String slug, String categoria, String sub, boolean activo) {
        String url = "https://electro-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'tecnologia', ?, ?, ?)", url, "Producto " + slug, categoria, sub, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("a smartphone round-trips storage, RAM and screen")
    void celular() {
        String url = producto("cel", "Celular", "Smartphone", true);
        AtributosCelular original = new AtributosCelular(256, 8, 6.59);
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
    }

    @Test
    @DisplayName("an accessory in Celular keeps a row of NULLs, so the backfill does not pick it up again")
    void celularSinDatos() {
        String url = producto("funda", "Celular", "Funda", true);
        assertThat(guardarYLeer(url, new AtributosCelular(0, 0, 0.0))).isEqualTo(new AtributosCelular(0, 0, 0.0));
        assertThat(jdbc.queryForObject("SELECT almacenamiento_gb IS NULL AND ram_gb IS NULL AND pulgadas IS NULL "
                + "FROM producto_attr_celular WHERE url = ?", Boolean.class, url)).isTrue();
        assertThat(repository.productosSinAtributos(10)).isEmpty();
    }

    @Test
    @DisplayName("a television round-trips inches")
    void televisor() {
        String url = producto("tv", "TV y Audio", "Televisor", true);
        assertThat(guardarYLeer(url, new AtributosTelevisor(65.0))).isEqualTo(new AtributosTelevisor(65.0));
        assertThat(guardarYLeer(url, new AtributosTelevisor(100.0))).isEqualTo(new AtributosTelevisor(100.0));
    }

    @Test
    @DisplayName("a fridge round-trips litres and a washer its load with a decimal")
    void heladeraYLavarropas() {
        String heladera = producto("hel", "Heladera", "Heladera", true);
        String lavarropas = producto("lav", "Lavarropas", "Lavarropas", true);
        assertThat(guardarYLeer(heladera, new AtributosHeladera(397))).isEqualTo(new AtributosHeladera(397));
        assertThat(guardarYLeer(lavarropas, new AtributosLavarropas(6.5))).isEqualTo(new AtributosLavarropas(6.5));
    }

    @Test
    @DisplayName("an appliance round-trips watts and fractional litres, and each of the four categorias lands in the same table")
    void electro() {
        for (String categoria : AtributosElectro.CATEGORIAS) {
            String url = producto("e-" + categoria.hashCode(), categoria, "", true);
            assertThat(guardarYLeer(url, new AtributosElectro(1700, 0.651))).isEqualTo(new AtributosElectro(1700, 0.651));
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_electro", Long.class))
                .isEqualTo((long) AtributosElectro.CATEGORIAS.size());
    }

    @Test
    @DisplayName("an unknown measure is stored as NULL, never as zero")
    void abstencion() {
        String url = producto("nada", "Pequeño Electrodoméstico", "Cafetera", true);
        guardarYLeer(url, new AtributosElectro(0, 0.0));
        assertThat(jdbc.queryForObject("SELECT watts IS NULL AND litros IS NULL FROM producto_attr_electro "
                + "WHERE url = ?", Boolean.class, url)).isTrue();
    }

    @Test
    @DisplayName("moving from Heladera to Lavarropas drops the fridge row")
    void cambioDeCategoria() {
        String url = producto("migra", "Heladera", "Heladera", true);
        guardarYLeer(url, new AtributosHeladera(300));
        jdbc.update("UPDATE productos SET categoria = 'Lavarropas' WHERE url = ?", url);
        guardarYLeer(url, new AtributosLavarropas(7.0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_heladera WHERE url = ?", Long.class, url))
                .isZero();
    }

    @Test
    @DisplayName("productosSinAtributos lists active rows without a fact row and carries the sub_categoria the extractors read")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Celular", "Smartphone", true);
        String sinFila = producto("sin-fila", "TV y Audio", "Televisor", true);
        String sinSub = producto("sin-sub", "Aspiradora", null, true);
        producto("inactivo", "Heladera", "Heladera", false);
        guardarYLeer(conFila, new AtributosCelular(128, 4, 0.0));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactlyInAnyOrder(sinFila, sinSub);
        assertThat(faltantes).filteredOn(p -> p.url().equals(sinFila)).extracting(Product::subCategoria)
                .containsExactly("Televisor");
        assertThat(faltantes).filteredOn(p -> p.url().equals(sinSub)).extracting(Product::subCategoria)
                .containsExactly("");
    }
}

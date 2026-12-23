package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — supplements: subtipo as lookup FK, size as family and value, abstention as NULL")
class AtributosRepositorySuplementoTest extends PostgresTestBase {

    private AtributosRepository repository;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        repository = new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()));
        jdbc = new JdbcTemplate(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private String producto(String slug, String categoria, boolean activo) {
        String url = "https://suplemento-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'suplementos', ?, ?)", url, "Producto " + slug, categoria, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("subtipo and size round-trip exactly, including a fractional pound conversion")
    void roundTrip() {
        String url = producto("whey", "Proteína", true);
        AtributosSuplemento original = new AtributosSuplemento("Proteína en Polvo", FamiliaDeTamanio.MASA, 907.184);
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
    }

    @Test
    @DisplayName("abstention is stored as NULL and read back as the empty shape")
    void abstencion() {
        String url = producto("nada", "Suplemento", true);
        assertThat(guardarYLeer(url, AtributosSuplemento.SIN_DATOS)).isEqualTo(AtributosSuplemento.SIN_DATOS);
        assertThat(jdbc.queryForObject("SELECT subtipo_id IS NULL AND tamanio_familia IS NULL "
                + "AND tamanio_valor IS NULL FROM producto_attr_suplemento WHERE url = ?", Boolean.class, url)).isTrue();
    }

    @Test
    @DisplayName("an upsert replaces the previous values")
    void upsert() {
        String url = producto("cambia", "Creatina", true);
        guardarYLeer(url, new AtributosSuplemento("Creatina", FamiliaDeTamanio.MASA, 300));
        AtributosSuplemento nuevo = new AtributosSuplemento("Creatina", FamiliaDeTamanio.CONTEO, 120);
        assertThat(guardarYLeer(url, nuevo)).isEqualTo(nuevo);
    }

    @Test
    @DisplayName("leaving the supplement categorias drops the row")
    void cambioDeCategoria() {
        String url = producto("migra", "Creatina", true);
        guardarYLeer(url, new AtributosSuplemento("Creatina", FamiliaDeTamanio.MASA, 300));
        jdbc.update("UPDATE productos SET categoria = 'Remera' WHERE url = ?", url);
        repository.guardar(List.of(new AtributosDeProducto(
                producto("otro", "BCAA", true), new AtributosSuplemento("BCAA", FamiliaDeTamanio.MASA, 200))));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_suplemento WHERE url = ?",
                Long.class, url)).isZero();
    }

    @Test
    @DisplayName("productosSinAtributos lists active supplements of any covered categoria without a row")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Gainer", true);
        String sinFila = producto("sin-fila", "Vitaminas", true);
        producto("inactivo", "Vitaminas", false);
        producto("otra", "Remera", true);
        guardarYLeer(conFila, new AtributosSuplemento("Gainer", FamiliaDeTamanio.MASA, 3000));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactly(sinFila);
        assertThat(faltantes.get(0).rubro()).isEqualTo("suplementos");
    }

    @Test
    @DisplayName("an Otros product is refilled only when its rubro is suplementos")
    void otrosDelRubroSuplementos() {
        String suplemento = producto("otros-suplemento", "Otros", true);
        jdbc.update("UPDATE productos SET rubro = 'indumentaria' WHERE url = ?", producto("otros-ropa", "Otros", true));
        jdbc.update("UPDATE productos SET rubro = NULL WHERE url = ?", producto("otros-sin-rubro", "Otros", true));

        assertThat(repository.productosSinAtributos(10)).extracting(Product::url).containsExactly(suplemento);
    }

    @Test
    @DisplayName("an Otros row is kept while the rubro is suplementos and dropped once it is not")
    void limpiezaDeOtros() {
        String url = producto("otros-cambia", "Otros", true);
        AtributosSuplemento gainer = new AtributosSuplemento("Gainer", FamiliaDeTamanio.MASA, 1500);
        assertThat(guardarYLeer(url, gainer)).isEqualTo(gainer);
        jdbc.update("UPDATE productos SET rubro = 'indumentaria' WHERE url = ?", url);

        repository.guardar(List.of(new AtributosDeProducto(
                producto("disparador", "BCAA", true), new AtributosSuplemento("BCAA", FamiliaDeTamanio.MASA, 200))));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_suplemento WHERE url = ?",
                Long.class, url)).isZero();
    }
}

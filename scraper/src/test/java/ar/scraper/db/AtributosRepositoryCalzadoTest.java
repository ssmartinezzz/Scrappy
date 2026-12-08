package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — footwear: model as lookup FK, use derived from the categoria, abstention as NULL")
class AtributosRepositoryCalzadoTest extends PostgresTestBase {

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
        String url = "https://calzado-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'indumentaria', ?, ?)", url, "Producto " + slug, categoria, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("a running shoe round-trips its model through the lookup and gets its use from the categoria")
    void conUsoYModelo() {
        String url = producto("run", "Zapatilla Running", true);
        AtributosCalzado original = new AtributosCalzado(UsoDeCalzado.RUNNING, "Ultraboost");
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT m.nombre FROM producto_attr_calzado a "
                + "JOIN modelo_calzado m ON m.id = a.modelo_id WHERE a.url = ?", String.class, url))
                .isEqualTo("Ultraboost");
    }

    @Test
    @DisplayName("an unknown model is stored as NULL")
    void abstencion() {
        String url = producto("plana", "Zapatilla", true);
        AtributosCalzado vacio = new AtributosCalzado(UsoDeCalzado.DESCONOCIDO, "");
        assertThat(guardarYLeer(url, vacio)).isEqualTo(vacio);
        assertThat(jdbc.queryForObject("SELECT modelo_id IS NULL "
                + "FROM producto_attr_calzado WHERE url = ?", Boolean.class, url)).isTrue();
    }

    @Test
    @DisplayName("the use follows the categoria on load: a reclassified product changes use without being rewritten")
    void usoSigueALaCategoria() {
        String url = producto("recat", "Zapatilla Urbana", true);
        guardarYLeer(url, new AtributosCalzado(UsoDeCalzado.URBANA, "Suede"));
        jdbc.update("UPDATE productos SET categoria = 'Zapatilla Skate' WHERE url = ?", url);
        assertThat(AtributosSql.cargar(jdbc, List.of(url)).get(url))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.SKATE, "Suede"));
    }

    @Test
    @DisplayName("a model outside the lookup is dropped to NULL instead of failing the batch")
    void modeloFueraDelLookup() {
        String url = producto("rara", "Zapatilla Urbana", true);
        assertThat(guardarYLeer(url, new AtributosCalzado(UsoDeCalzado.URBANA, "modelo-que-no-existe")))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.URBANA, ""));
    }

    @Test
    @DisplayName("leaving the footwear categorias drops the footwear row")
    void cambioDeCategoria() {
        String url = producto("migra", "Sneaker", true);
        guardarYLeer(url, new AtributosCalzado(UsoDeCalzado.SNEAKER, "Yeezy"));
        jdbc.update("UPDATE productos SET categoria = 'Remera' WHERE url = ?", url);
        String otra = producto("otra", "Sneaker", true);
        guardarYLeer(otra, new AtributosCalzado(UsoDeCalzado.SNEAKER, ""));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_calzado WHERE url = ?", Long.class, url))
                .isZero();
    }

    @Test
    @DisplayName("productosSinAtributos lists active footwear without a row, across every Zapatilla categoria")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Zapatilla Skate", true);
        String sinFila = producto("sin-fila", "Zapatilla Trekking", true);
        String plana = producto("plana", "Zapatilla", true);
        producto("inactivo", "Zapatilla Running", false);
        guardarYLeer(conFila, new AtributosCalzado(UsoDeCalzado.SKATE, ""));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactlyInAnyOrder(sinFila, plana);
    }
}

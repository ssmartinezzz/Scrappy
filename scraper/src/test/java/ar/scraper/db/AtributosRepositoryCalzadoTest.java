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

@DisplayName("AtributosRepository — footwear: use and model as lookup FKs, abstention as NULL")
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
    @DisplayName("a running shoe round-trips its use and model through the lookups")
    void conUsoYModelo() {
        String url = producto("run", "Zapatilla Running", true);
        AtributosCalzado original = new AtributosCalzado(UsoDeCalzado.RUNNING, "ultraboost");
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT u.nombre || '/' || m.nombre FROM producto_attr_calzado a "
                + "JOIN uso_calzado u ON u.id = a.uso_id JOIN modelo_calzado m ON m.id = a.modelo_id "
                + "WHERE a.url = ?", String.class, url)).isEqualTo("Running/ultraboost");
    }

    @Test
    @DisplayName("an unknown use and model are stored as NULL")
    void abstencion() {
        String url = producto("plana", "Zapatilla", true);
        AtributosCalzado vacio = new AtributosCalzado(UsoDeCalzado.DESCONOCIDO, "");
        assertThat(guardarYLeer(url, vacio)).isEqualTo(vacio);
        assertThat(jdbc.queryForObject("SELECT uso_id IS NULL AND modelo_id IS NULL "
                + "FROM producto_attr_calzado WHERE url = ?", Boolean.class, url)).isTrue();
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
        guardarYLeer(url, new AtributosCalzado(UsoDeCalzado.SNEAKER, "yeezy"));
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

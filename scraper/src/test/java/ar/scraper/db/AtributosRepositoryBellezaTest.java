package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.belleza.Concentracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — perfumes and deodorants: concentration as lookup FK, unknown volume as NULL")
class AtributosRepositoryBellezaTest extends PostgresTestBase {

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
        String url = "https://belleza-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'belleza', ?, ?)", url, "Producto " + slug, categoria, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("a perfume round-trips volume and concentration")
    void perfume() {
        String url = producto("p", "Perfume", true);
        AtributosPerfume original = new AtributosPerfume(100, Concentracion.EAU_DE_PARFUM);
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT c.nombre FROM producto_attr_perfume a "
                + "JOIN concentracion_perfume c ON c.id = a.concentracion_id WHERE a.url = ?", String.class, url))
                .isEqualTo("Eau de Parfum");
    }

    @Test
    @DisplayName("an unknown volume and concentration are stored as NULL")
    void abstencion() {
        String url = producto("nada", "Perfume", true);
        assertThat(guardarYLeer(url, new AtributosPerfume(0, Concentracion.DESCONOCIDA)))
                .isEqualTo(new AtributosPerfume(0, Concentracion.DESCONOCIDA));
        assertThat(jdbc.queryForObject("SELECT volumen_ml IS NULL AND concentracion_id IS NULL "
                + "FROM producto_attr_perfume WHERE url = ?", Boolean.class, url)).isTrue();
    }

    @Test
    @DisplayName("a deodorant round-trips its volume in its own table")
    void desodorante() {
        String url = producto("d", "Desodorante", true);
        assertThat(guardarYLeer(url, new AtributosDesodorante(150))).isEqualTo(new AtributosDesodorante(150));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_perfume WHERE url = ?", Long.class, url))
                .isZero();
    }

    @Test
    @DisplayName("moving from Perfume to Desodorante drops the perfume row")
    void cambioDeCategoria() {
        String url = producto("migra", "Perfume", true);
        guardarYLeer(url, new AtributosPerfume(50, Concentracion.COLONIA));
        jdbc.update("UPDATE productos SET categoria = 'Desodorante' WHERE url = ?", url);
        guardarYLeer(url, new AtributosDesodorante(50));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_perfume WHERE url = ?", Long.class, url))
                .isZero();
    }

    @Test
    @DisplayName("productosSinAtributos lists active perfumes and deodorants without a row")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Perfume", true);
        String sinFila = producto("sin-fila", "Desodorante", true);
        producto("inactivo", "Perfume", false);
        guardarYLeer(conFila, new AtributosPerfume(30, Concentracion.EXTRACTO));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactly(sinFila);
        assertThat(faltantes.get(0).rubro()).isEqualTo("belleza");
    }
}

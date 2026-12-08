package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosJuguete;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — toys: franchise as lookup FK, no franchise as NULL")
class AtributosRepositoryJugueteTest extends PostgresTestBase {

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
        String url = "https://juguete-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, activo) "
                + "VALUES (?, 'Sitio', ?, 1000, 'juguetes', ?, ?)", url, "Producto " + slug, categoria, activo);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("a franchise round-trips through the lookup, accent included")
    void conFranquicia() {
        String url = producto("poke", "TCG", true);
        AtributosJuguete original = new AtributosJuguete("Pokémon");
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT f.nombre FROM producto_attr_juguete a "
                + "JOIN franquicia_juguete f ON f.id = a.franquicia_id WHERE a.url = ?", String.class, url))
                .isEqualTo("Pokémon");
    }

    @Test
    @DisplayName("no franchise is stored as NULL and a franchise outside the lookup is dropped to NULL")
    void abstencion() {
        String vacio = producto("vacio", "Juguete", true);
        assertThat(guardarYLeer(vacio, new AtributosJuguete(""))).isEqualTo(new AtributosJuguete(""));
        assertThat(jdbc.queryForObject("SELECT franquicia_id IS NULL FROM producto_attr_juguete WHERE url = ?",
                Boolean.class, vacio)).isTrue();
        String ajena = producto("ajena", "Peluche", true);
        assertThat(guardarYLeer(ajena, new AtributosJuguete("Franquicia Inventada"))).isEqualTo(new AtributosJuguete(""));
    }

    @Test
    @DisplayName("leaving the toy categorias drops the toy row")
    void cambioDeCategoria() {
        String url = producto("migra", "LEGO", true);
        guardarYLeer(url, new AtributosJuguete("Star Wars"));
        jdbc.update("UPDATE productos SET categoria = 'Remera' WHERE url = ?", url);
        String otra = producto("otra", "Juguete", true);
        guardarYLeer(otra, new AtributosJuguete(""));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_attr_juguete WHERE url = ?", Long.class, url))
                .isZero();
    }

    @Test
    @DisplayName("productosSinAtributos lists active toys without a row across the six toy categorias")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Peluche", true);
        String sinFila = producto("sin-fila", "Juego de Mesa", true);
        producto("inactivo", "TCG", false);
        guardarYLeer(conFila, new AtributosJuguete("Disney"));

        List<Product> faltantes = repository.productosSinAtributos(10);

        assertThat(faltantes).extracting(Product::url).containsExactly(sinFila);
    }
}

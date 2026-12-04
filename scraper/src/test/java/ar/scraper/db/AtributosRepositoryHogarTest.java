package ar.scraper.db;

import ar.scraper.catalog.AtributosPort.AtributosDeProducto;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.TestTransactions;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosPintura;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosRepository — colchon, pintura and iluminacion: measures as columns, abstention as NULL")
class AtributosRepositoryHogarTest extends PostgresTestBase {

    private AtributosRepository repository;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        repository = new AtributosRepository(TestTransactions.aware(dataSource()), TestTransactions.manager(dataSource()));
        jdbc = new JdbcTemplate(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private String producto(String slug, String categoria, String sub) {
        String url = "https://hogar-repo.test/" + slug;
        jdbc.update("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) "
                + "VALUES (?, 'Sitio', ?, 1000, 'hogar', ?, ?)", url, "Producto " + slug, categoria, sub);
        return url;
    }

    private Atributos guardarYLeer(String url, Atributos atributos) {
        assertThat(repository.guardar(List.of(new AtributosDeProducto(url, atributos)))).isEqualTo(1);
        return AtributosSql.cargar(jdbc, List.of(url)).get(url);
    }

    @Test
    @DisplayName("a mattress round-trips its three dimensions and keeps the size class in sub_categoria untouched")
    void colchon() {
        String url = producto("col", "Colchón", "2 Plazas");
        AtributosColchon original = new AtributosColchon(140, 190, 24);
        assertThat(guardarYLeer(url, original)).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT sub_categoria FROM productos WHERE url = ?", String.class, url))
                .isEqualTo("2 Plazas");
    }

    @Test
    @DisplayName("a mattress with only width and length stores NULL for the height")
    void colchonSinAlto() {
        String url = producto("col-sin-alto", "Colchón", "King");
        assertThat(guardarYLeer(url, new AtributosColchon(180, 200, 0))).isEqualTo(new AtributosColchon(180, 200, 0));
        assertThat(jdbc.queryForObject("SELECT alto_cm IS NULL FROM producto_attr_colchon WHERE url = ?",
                Boolean.class, url)).isTrue();
    }

    @Test
    @DisplayName("paint litres and lamp watts round-trip their decimals")
    void pinturaEIluminacion() {
        String pintura = producto("pin", "Pintura", "");
        String lampara = producto("lam", "Iluminación", "Velador");
        assertThat(guardarYLeer(pintura, new AtributosPintura(0.946))).isEqualTo(new AtributosPintura(0.946));
        assertThat(guardarYLeer(lampara, new AtributosIluminacion(2.5))).isEqualTo(new AtributosIluminacion(2.5));
    }

    @Test
    @DisplayName("an unknown measure is stored as NULL, never as zero")
    void abstencion() {
        String pintura = producto("pin-nada", "Pintura", "");
        String lampara = producto("lam-nada", "Iluminación", "");
        guardarYLeer(pintura, new AtributosPintura(0.0));
        guardarYLeer(lampara, new AtributosIluminacion(0.0));
        assertThat(jdbc.queryForObject("SELECT litros IS NULL FROM producto_attr_pintura WHERE url = ?",
                Boolean.class, pintura)).isTrue();
        assertThat(jdbc.queryForObject("SELECT watts IS NULL FROM producto_attr_iluminacion WHERE url = ?",
                Boolean.class, lampara)).isTrue();
        assertThat(repository.productosSinAtributos(10)).isEmpty();
    }

    @Test
    @DisplayName("productosSinAtributos lists the three categorias without a fact row")
    void productosSinAtributos() {
        String conFila = producto("con-fila", "Colchón", "1 Plaza");
        String colchon = producto("sin-colchon", "Colchón", "1 Plaza");
        String pintura = producto("sin-pintura", "Pintura", "");
        String lampara = producto("sin-lampara", "Iluminación", "");
        guardarYLeer(conFila, new AtributosColchon(80, 190, 0));

        assertThat(repository.productosSinAtributos(10)).extracting(p -> p.url())
                .containsExactlyInAnyOrder(colchon, pintura, lampara);
    }
}

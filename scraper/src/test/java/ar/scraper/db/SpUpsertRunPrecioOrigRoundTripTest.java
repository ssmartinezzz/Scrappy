package ar.scraper.db;

import ar.scraper.aggregator.text.PrecioParser;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Price normalization")
@Story("precio_orig round-trips through sp_upsert_run as a real double")
@DisplayName("V17 — sp_upsert_run precio_orig round-trip")
class SpUpsertRunPrecioOrigRoundTripTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url, Double precioOrig) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(1000.0)
                .precioOriginal(precioOrig)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }

    @Test
    @DisplayName("3 productos (parseable / sin precio original / no parseó en el scrape) upsertean juntos, sin swallow")
    void tresProductosRoundTripeanSinSwallow() throws Exception {
        String urlParseable = "https://site.com/precio-orig-parseable";
        String urlSinOriginal = "https://site.com/precio-orig-ausente";
        String urlNoParseoEnElScrape = "https://site.com/precio-orig-no-parseo";

        Double parseable = 45000.0;
        Double sinOriginal = null;
        Double noParseoEnElScrape = PrecioParser.parse("no es un precio").isPresent()
                ? PrecioParser.parse("no es un precio").getAsDouble() : null;
        assertThat(noParseoEnElScrape).as("fixture assumption: este string no parsea").isNull();

        var stats = db.upsertProductos(List.of(
                producto(urlParseable, parseable),
                producto(urlSinOriginal, sinOriginal),
                producto(urlNoParseoEnElScrape, noParseoEnElScrape)
        ));

        assertThat(stats.nuevos())
                .as("los 3 productos se insertaron — 0 significaría que sp_upsert_run rollbackeó todo el batch")
                .isEqualTo(3);

        assertThat(precioOrigColumna(urlParseable)).isEqualTo(45000.0);
        assertThat(precioOrigEsNull(urlSinOriginal)).isTrue();
        assertThat(precioOrigEsNull(urlNoParseoEnElScrape)).isTrue();
    }

    private Double precioOrigColumna(String url) throws Exception {
        try (var c = dataSource().getConnection();
             var ps = c.prepareStatement("SELECT precio_orig FROM productos WHERE url=?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                double v = rs.getDouble(1);
                return rs.wasNull() ? null : v;
            }
        }
    }

    private boolean precioOrigEsNull(String url) throws Exception {
        return precioOrigColumna(url) == null;
    }
}

package ar.scraper.web;

import ar.scraper.db.TestDatabaseServices;
import ar.scraper.web.support.Wire;
import ar.scraper.scrape.ScraperStatus;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.db.DatabaseService;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.UsuarioDePrueba;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Sitios / Config / Wiring")
@Story("DELETE /api/db/productos — protected by live favoritos")
@DisplayName("DbAdminController.limpiarProductos — 409 when favoritos block the wipe")
class CatalogWipeProtectedFavoritosTest extends PostgresTestBase {

    private DatabaseService db;
    private ScraperService service;
    private ResultAggregator aggregator;
    private DbAdminController endpoints;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        service = mock(ScraperService.class);
        aggregator = mock(ResultAggregator.class);
        when(service.getStatus()).thenReturn(ScraperStatus.IDLE);
        endpoints = new DbAdminController(service, db.mlOutput(), db.productos(), aggregator);
    }

    private Product producto(String url) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(1000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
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

    private int contar(String tabla) throws SQLException {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM " + tabla);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    @DisplayName("Wipe blocked by favourites: 409 with count, nothing deleted")
    void wipeBlockedByFavoritesReturns409AndDeletesNothing() throws Exception {
        String url = "https://site.com/wipe-blocked";
        db.upsertProductos(List.of(producto(url)));
        db.guardarFavorito(yo(), url, "Sitio", "Producto");

        var resp = Wire.answer(() -> endpoints.limpiarProductos());

        assertThat(resp.getStatusCode().value()).isEqualTo(409);
        assertThat(Wire.error(resp).path("message").asText()).contains("1");

        assertThat(contar("productos")).isEqualTo(1);
        assertThat(contar("precio_historico")).isEqualTo(1);
        assertThat(contar("favoritos")).isEqualTo(1);

        verify(service, never()).clearLastResult();
        verifyNoInteractions(aggregator);
    }

    @Test
    @DisplayName("Wipe with no favourites: succeeds and cascades")
    void wipeSucceedsAndCascadesWhenNoFavoritesExist() throws Exception {
        String url = "https://site.com/wipe-clean";
        db.upsertProductos(List.of(producto(url)));

        var resp = Wire.answer(() -> endpoints.limpiarProductos());

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(contar("productos")).isZero();
        assertThat(contar("precio_historico")).isZero();
    }

    private UUID yo() {
        return UsuarioDePrueba.yo(dataSource());
    }
}

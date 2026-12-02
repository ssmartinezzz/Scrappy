package ar.scraper.web;

import ar.scraper.db.TestDatabaseServices;
import ar.scraper.web.support.Wire;

import ar.scraper.indices.IndiceService;

import ar.scraper.config.ScraperConfig;
import ar.scraper.db.DatabaseService;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Filtros / Facets")
@Story("Contadores globales del catálogo")
@DisplayName("CatalogoController — rubros / gymratCount / packCount")
class CatalogoContadoresGlobalesTest extends ar.scraper.db.support.PostgresTestBase {

    private ScraperService  service;
    private ScraperConfig   config;
    private DatabaseService db;
    private CatalogoController controller;

    @BeforeEach
    void setUp() {
        wireController();
        when(config.getMoneda()).thenReturn("ARS");
    }

    @Step("Wire CatalogoController with mocked collaborators")
    private void wireController() {
        service = mock(ScraperService.class);
        config  = mock(ScraperConfig.class);
        db      = TestDatabaseServices.create(dataSource());
        IndiceService indiceService = mock(IndiceService.class);
        when(indiceService.deflactorParaRubro(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(ar.scraper.indices.Deflactor.NEUTRO);
        controller = new CatalogoController(service, db.presets(), db.historial(), db.catalogQuery(), db.productos(), config, indiceService);
    }

    private final java.util.List<Product> sembrados = new java.util.ArrayList<>();

    private void sembrar(Product... productos) {
        sembrados.addAll(java.util.List.of(productos));
        db.upsertProductos(java.util.List.copyOf(sembrados));
    }

    private Product producto(String url, double precio, String rubro, boolean gymrat, int unidades) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto " + url)
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("img")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro(rubro)
                .gymrat(gymrat)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(unidades)
                .subCategoria("")
                .visual(Product.VisualAttrs.EMPTY)
                .build();
    }

    private void publicar(Product... productos) {
        sembrar(productos);
    }

    private JsonNode facetsDeData(String rubroFiltro) {
        ResponseEntity<?> resp = controller.data(
                1, 24, null, null, null, null, null, null, null, null, rubroFiltro, null,
                "precio_asc", null, null, null, null, null, null, null, null, null, null);
        return Wire.data(resp).path("meta").path("facets");
    }

    @Test
    @DisplayName("rubros cuenta productos por rubro, con la clave en minúsculas")
    void rubrosCuentaPorRubroEnMinusculas() {
        publicar(producto("u/1", 100, "indumentaria", false, 1),
                 producto("u/2", 200, "indumentaria", false, 1),
                 producto("u/3", 300, "tecnologia", false, 1));

        JsonNode rubros = facetsDeData(null).path("rubros");

        assertThat(rubros.path("indumentaria").asInt()).isEqualTo(2);
        assertThat(rubros.path("tecnologia").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("un rubro en blanco ya no puede ni entrar al catálogo")
    void rubroEnBlancoNoEntra() {
        publicar(producto("u/1", 100, "indumentaria", false, 1));
        publicar(producto("u/2", 200, "", false, 1));

        JsonNode rubros = facetsDeData(null).path("rubros");

        assertThat(rubros.size()).isEqualTo(1);
        assertThat(rubros.path("indumentaria").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("gymratCount cuenta los productos marcados gymrat")
    void gymratCountCuentaLosMarcados() {
        publicar(producto("u/1", 100, "indumentaria", true, 1),
                 producto("u/2", 200, "indumentaria", true, 1),
                 producto("u/3", 300, "indumentaria", false, 1));

        assertThat(facetsDeData(null).path("gymratCount").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("packCount cuenta los productos con más de una unidad")
    void packCountCuentaLosDeVariasUnidades() {
        publicar(producto("u/1", 100, "suplementos", false, 3),
                 producto("u/2", 200, "suplementos", false, 1),
                 producto("u/3", 300, "suplementos", false, 6));

        assertThat(facetsDeData(null).path("packCount").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("los contadores son del catálogo completo, no de la página filtrada")
    void losContadoresSonDelCatalogoCompletoNoDeLaPaginaFiltrada() {
        publicar(producto("u/1", 100, "indumentaria", true, 4),
                 producto("u/2", 200, "indumentaria", true, 1),
                 producto("u/3", 300, "tecnologia", false, 1));

        JsonNode facets = facetsDeData("tecnologia");

        assertThat(facets.path("gymratCount").asInt()).isEqualTo(2);
        assertThat(facets.path("packCount").asInt()).isEqualTo(1);
        assertThat(facets.path("rubros").path("indumentaria").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("/api/facets publica gymratCount y packCount con los mismos valores que /api/data")
    void facetsPublicaLosMismosContadores() {
        publicar(producto("u/1", 100, "indumentaria", true, 2),
                 producto("u/2", 200, "indumentaria", true, 1),
                 producto("u/3", 300, "indumentaria", false, 5));

        JsonNode body = Wire.data(controller.facets());
        JsonNode deData = facetsDeData(null);

        assertThat(body.path("gymratCount").asInt())
                .isEqualTo(deData.path("gymratCount").asInt()).isEqualTo(2);
        assertThat(body.path("packCount").asInt())
                .isEqualTo(deData.path("packCount").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("/api/facets NO publica el histograma de rubros — solo /api/data lo hace")
    void facetsNoPublicaRubros() {
        publicar(producto("u/1", 100, "indumentaria", false, 1));

        assertThat(Wire.data(controller.facets()).has("rubros")).isFalse();
        assertThat(facetsDeData(null).has("rubros")).isTrue();
    }

    @Test
    @DisplayName("un catálogo sin gymrat ni packs reporta cero, no omite las claves")
    void catalogoSinGymratNiPacksReportaCero() {
        publicar(producto("u/1", 100, "indumentaria", false, 1));

        JsonNode facets = facetsDeData(null);
        assertThat(facets.path("gymratCount").asInt()).isZero();
        assertThat(facets.path("packCount").asInt()).isZero();
        assertThat(Wire.data(controller.facets()).path("gymratCount").asInt()).isZero();
    }
}

package ar.scraper.web;

import ar.scraper.web.support.Wire;
import ar.scraper.outfits.OutfitService;


import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.catalog.Facets;
import ar.scraper.model.Product;
import ar.scraper.outfits.RecommendationService;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@Epic("REST API")
@Feature("Suplementos")
@DisplayName("SuplementosController — Suplementos builder endpoint")
class SuplementosControllerTest {

    private ScraperService service;
    private OutfitService outfitService;
    private SuplementosController controller;

    @BeforeEach
    void setUp() {
        wireController();
    }

    @Step("Wire SuplementosController with mocked collaborators")
    private void wireController() {
        service               = mock(ScraperService.class);
        outfitService         = mock(OutfitService.class);
        controller = new SuplementosController(service, outfitService);
    }

    @Test
    void suplementosTipos_listsEverySubtypeWithItsGroup() {
        var resp = controller.suplementosTipos();
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.get("tipos").isArray()).isTrue();
        assertThat(body.get("tipos").size()).isGreaterThan(0);
        body.get("tipos").forEach(t -> {
            assertThat(t.get("tipo").asText()).isNotBlank();
            assertThat(t.has("grupo")).isTrue();
        });
    }

    @Test
    void suplementosTipos_preservesComboOrder() {
        var resp = controller.suplementosTipos();
        JsonNode tipos = Wire.data(resp).get("tipos");

        assertThat(tipos.get(0).get("tipo").asText()).isEqualTo("Proteína en Polvo");
    }

    @Test
    void suplementosTipos_needsNoCatalog() {
        when(service.getLastResult()).thenReturn(null);

        assertThat(controller.suplementosTipos().getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void suplementosTipos_coversEveryTypeTheBuilderCanReturn() {
        JsonNode tipos = Wire.data(controller.suplementosTipos()).get("tipos");
        Set<String> expuestos = new java.util.HashSet<>();
        tipos.forEach(t -> expuestos.add(t.get("tipo").asText()));

        assertThat(expuestos).containsAll(OutfitService.TIPOS_SUPLEMENTO);
    }

    @Test
    void suplementosTipos_countsAreNullWithoutACatalog() {
        when(service.getLastResult()).thenReturn(null);

        JsonNode tipos = Wire.data(controller.suplementosTipos()).get("tipos");

        tipos.forEach(t -> assertThat(t.get("cantidad").isNull()).isTrue());
        verifyNoInteractions(outfitService);
    }

    @Test
    void suplementosTipos_countsWhatTheBuilderCouldPick() {
        when(service.getLastResult()).thenReturn(mockResult(List.of(
                suplemento("Creatina A 300g", "https://t/a", true),
                suplemento("Creatina B 300g", "https://t/b", null),
                suplemento("Creatina C 300g", "https://t/c", false))));
        var real = new SuplementosController(service, new OutfitService(new RecommendationService()));

        JsonNode tipos = Wire.data(real.suplementosTipos()).get("tipos");

        assertThat(cantidadDe(tipos, "Creatina")).isEqualTo(2);
        assertThat(cantidadDe(tipos, "Magnesio")).isZero();
    }

    private static int cantidadDe(JsonNode tipos, String nombre) {
        for (JsonNode t : tipos) {
            if (nombre.equals(t.get("tipo").asText())) return t.get("cantidad").asInt();
        }
        throw new AssertionError("missing type " + nombre);
    }

    private static Product suplemento(String nombre, String url, Boolean enStock) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("entreno").nombre(nombre).precio(1000).url(url).imagenUrl("img")
                .categoria("Creatina").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("ENA").rubro("suplementos").enStock(enStock)
                .stockChequeadoAt(enStock == null ? null : Instant.now())
                .build());
    }

    @Test
    void suplementosBuilder_returns204WhenNoCatalog() {
        when(service.getLastResult()).thenReturn(null);

        var resp = controller.suplementosBuilder("Proteína", 0, "");

        assertThat(resp.getStatusCode().value()).isEqualTo(204);
        verifyNoInteractions(outfitService);
    }

    @Test
    void suplementosBuilder_returns400WhenTiposIsBlank() {
        Allure.parameter("tipos", "");
        var resp = Wire.answer(() -> controller.suplementosBuilder("", 0, ""));

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(outfitService);
    }

    @Test
    void suplementosBuilder_returns400WhenTiposIsNull() {
        var resp = Wire.answer(() -> controller.suplementosBuilder(null, 0, ""));

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(outfitService);
    }

    @Test
    void suplementosBuilder_returns200WithEmptyListWhenNoMatches() {
        when(service.getLastResult()).thenReturn(mockResult(List.of()));
        when(outfitService.armarComboSuplementos(any(), anyDouble(), any(), any())).thenReturn(List.of());

        var resp = controller.suplementosBuilder("Proteína", 0, "");
        JsonNode body = Wire.data(resp);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(body.get("picks").isArray()).isTrue();
        assertThat(body.get("picks").size()).isEqualTo(0);
        assertThat(body.get("sinStock").isArray()).isTrue();
    }

    @Test
    void suplementosBuilder_returnsOnePickPerRequestedType() {
        when(service.getLastResult()).thenReturn(mockResult(List.of()));
        var pick1 = new OutfitService.SupplementPick(
                "Proteína en Polvo", "Sitio1", "Whey 1kg", 5000.0, "https://a.com/p1", "img1.jpg", "ENA", null);
        var pick2 = new OutfitService.SupplementPick(
                "Creatina", "Sitio2", "Creatina 300g", 3000.0, "https://a.com/p2", "img2.jpg", "STAR", null);
        when(outfitService.armarComboSuplementos(any(), anyDouble(), any(), any()))
                .thenReturn(List.of(pick1, pick2));

        var resp = controller.suplementosBuilder("Proteína en Polvo,Creatina", 0, "");
        JsonNode picks = Wire.data(resp).get("picks");

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(picks.size()).isEqualTo(2);
        assertThat(picks.get(0).get("tipo").asText()).isEqualTo("Proteína en Polvo");
        assertThat(picks.get(0).get("nombre").asText()).isEqualTo("Whey 1kg");
        assertThat(picks.get(0).get("precio").asDouble()).isEqualTo(5000.0);
        assertThat(picks.get(0).get("url").asText()).isEqualTo("https://a.com/p1");
        assertThat(picks.get(1).get("tipo").asText()).isEqualTo("Creatina");
    }

    @Test
    void suplementosBuilder_passesPresupuestoToService() {
        when(service.getLastResult()).thenReturn(mockResult(List.of()));
        when(outfitService.armarComboSuplementos(any(), anyDouble(), any(), any())).thenReturn(List.of());

        Allure.parameter("presupuesto", 50000);
        controller.suplementosBuilder("Proteína", 50000, "");

        verify(outfitService).armarComboSuplementos(any(), eq(50000.0), any(), any());
    }

    @Test
    void suplementosBuilder_passesOnlyRequestedTiposToService() {
        when(service.getLastResult()).thenReturn(mockResult(List.of()));
        when(outfitService.armarComboSuplementos(any(), anyDouble(), any(), any())).thenReturn(List.of());

        controller.suplementosBuilder("Proteína,Creatina", 0, "");

        verify(outfitService).armarComboSuplementos(any(), anyDouble(), eq(Set.of("Proteína", "Creatina")), any());
    }

    private AggregatedResult mockResult(List<Product> products) {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        return new AggregatedResult(products, Map.of(), Map.of(), facets, 0, 0);
    }
}

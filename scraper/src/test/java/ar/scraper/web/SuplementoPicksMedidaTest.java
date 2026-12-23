package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.catalog.Facets;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.model.Product;
import ar.scraper.outfits.OutfitService;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.outfits.SavedOutfitsPort;
import ar.scraper.web.support.SujetoDePrueba;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Suplementos")
@DisplayName("Supplement picks — size and unit price on the wire")
class SuplementoPicksMedidaTest {

    private final ScraperService service = mock(ScraperService.class);
    private final OutfitService outfitService = new OutfitService(new RecommendationService());

    @AfterEach
    void limpiarContexto() {
        SujetoDePrueba.salir();
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Creatina Monohidrato 907g; 204478; 907; g; 22544.43; 100",
            "Creatina liquida 500 ml; 10000; 500; ml; 2000.0; 100",
            "Creatina 120 caps; 27480; 120; cápsula; 229.0; 1"
    })
    void aPickCarriesItsSizeAndUnitPrice(String nombre, double precio, double valor, String unidad,
                                         double precioUnitario, int cada) {
        JsonNode pick = pickDelBuilder(suplemento(nombre, precio));

        assertThat(pick.get("tamanio").get("valor").asDouble()).isEqualTo(valor);
        assertThat(pick.get("tamanio").get("unidad").asText()).isEqualTo(unidad);
        assertThat(pick.get("precioUnitario").get("valor").asDouble()).isEqualTo(precioUnitario);
        assertThat(pick.get("precioUnitario").get("cada").asInt()).isEqualTo(cada);
        assertThat(pick.get("precioUnitario").get("unidad").asText()).isEqualTo(unidad);
    }

    @Test
    void anUnknownSizeIsAnExplicitNull() {
        JsonNode pick = pickDelBuilder(suplemento("Creatina Monohidrato", 1000));

        assertThat(pick.has("tamanio")).isTrue();
        assertThat(pick.get("tamanio").isNull()).isTrue();
        assertThat(pick.has("precioUnitario")).isTrue();
        assertThat(pick.get("precioUnitario").isNull()).isTrue();
    }

    @Test
    void theGymOutfitComboCarriesTheSameFields() {
        Product creatina = suplemento("Creatina Monohidrato 300g", 3000);
        when(service.getLastResult()).thenReturn(resultado(creatina));
        FeedbackPort feedback = mock(FeedbackPort.class);
        SujetoDePrueba.entrar("ADMIN");
        var controller = new OutfitsController(service, feedback, mock(SavedOutfitsPort.class), outfitService,
                new ar.scraper.security.ActorResolver());

        JsonNode pick = Wire.data(controller.outfits("hombre", 0, "", 0)).get("suplementos").get(0);

        assertThat(pick.get("tamanio").get("valor").asDouble()).isEqualTo(300.0);
        assertThat(pick.get("precioUnitario").get("valor").asDouble()).isEqualTo(1000.0);
    }

    private JsonNode pickDelBuilder(Product producto) {
        when(service.getLastResult()).thenReturn(resultado(producto));
        var controller = new SuplementosController(service, outfitService);
        return Wire.data(controller.suplementosBuilder("Creatina", 0, "")).get("picks").get(0);
    }

    private static Product suplemento(String nombre, double precio) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria("Creatina")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("ENA")
                .rubro("suplementos")
                .gymrat(false)
                .build());
    }

    private static AggregatedResult resultado(Product producto) {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        return new AggregatedResult(List.of(producto), Map.of(), Map.of(), facets, 0, 0);
    }
}

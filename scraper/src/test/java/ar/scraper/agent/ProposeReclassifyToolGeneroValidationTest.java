package ar.scraper.agent;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.Facets;
import ar.scraper.db.DatabaseService;
import ar.scraper.model.Product;
import ar.scraper.web.ScraperService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@Epic("LLM Catalog Agent")
@Feature("Catalog tools")
@Story("propose_reclassify — genero validated against the CHECK domain (V6)")
@DisplayName("ProposeReclassifyTool — genero domain validation")
class ProposeReclassifyToolGeneroValidationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(strings = {"hombre", "mujer", "unisex", "infantil"})
    @DisplayName("every legal non-blank genero value → accepted, proposal carries it through")
    void legalGeneroIsAccepted(String genero) throws Exception {
        DatabaseService db = mock(DatabaseService.class);
        ScraperService service = mock(ScraperService.class);
        Product current = producto("https://a.com/1", "Zapatilla SAD Adidas", "Zapatilla Running", "hombre");
        when(service.getLastResult()).thenReturn(mockResult(List.of(current)));

        ProposeReclassifyTool tool = new ProposeReclassifyTool(service);
        JsonNode args = MAPPER.createObjectNode()
                .put("url", "https://a.com/1")
                .put("categoria", "Buzo")
                .put("genero", genero);
        ToolResult result = tool.execute(args);

        assertThat(result.isError()).isFalse();
        ReclassifyProposal proposal = MAPPER.readValue(result.content(), ReclassifyProposal.class);
        assertThat(proposal.generoPropuesto()).isEqualTo(genero);
        verifyNoInteractions(db);
    }

    @Test
    @DisplayName("no genero param → falls back to the current value, no validation error")
    void missingGeneroFallsBackToCurrent() throws Exception {
        DatabaseService db = mock(DatabaseService.class);
        ScraperService service = mock(ScraperService.class);
        Product current = producto("https://a.com/1", "Zapatilla SAD Adidas", "Zapatilla Running", "hombre");
        when(service.getLastResult()).thenReturn(mockResult(List.of(current)));

        ProposeReclassifyTool tool = new ProposeReclassifyTool(service);
        JsonNode args = MAPPER.createObjectNode()
                .put("url", "https://a.com/1")
                .put("categoria", "Buzo");
        ToolResult result = tool.execute(args);

        assertThat(result.isError()).isFalse();
        ReclassifyProposal proposal = MAPPER.readValue(result.content(), ReclassifyProposal.class);
        assertThat(proposal.generoPropuesto()).isEqualTo("hombre");
        verifyNoInteractions(db);
    }

    @Test
    @DisplayName("blank current genero (GenderResolver's abstention sentinel), no override → accepted, stays blank")
    void blankCurrentGeneroWithNoOverrideIsAccepted() throws Exception {
        DatabaseService db = mock(DatabaseService.class);
        ScraperService service = mock(ScraperService.class);
        Product current = producto("https://a.com/1", "Producto Sin Genero", "Zapatilla Running", "");
        when(service.getLastResult()).thenReturn(mockResult(List.of(current)));

        ProposeReclassifyTool tool = new ProposeReclassifyTool(service);
        JsonNode args = MAPPER.createObjectNode()
                .put("url", "https://a.com/1")
                .put("categoria", "Buzo");
        ToolResult result = tool.execute(args);

        assertThat(result.isError()).isFalse();
        ReclassifyProposal proposal = MAPPER.readValue(result.content(), ReclassifyProposal.class);
        assertThat(proposal.generoPropuesto()).isEqualTo("");
        verifyNoInteractions(db);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mujer", "Femenino", "MUJER", "hombres", "nene"})
    @DisplayName("out-of-domain / unnormalised genero → is_error, no write")
    void outOfDomainGeneroIsError(String badGenero) {
        DatabaseService db = mock(DatabaseService.class);
        ScraperService service = mock(ScraperService.class);
        Product current = producto("https://a.com/1", "Zapatilla SAD Adidas", "Zapatilla Running", "hombre");
        when(service.getLastResult()).thenReturn(mockResult(List.of(current)));

        ProposeReclassifyTool tool = new ProposeReclassifyTool(service);
        JsonNode args = MAPPER.createObjectNode()
                .put("url", "https://a.com/1")
                .put("categoria", "Buzo")
                .put("genero", badGenero);
        ToolResult result = tool.execute(args);

        assertThat(result.isError()).isTrue();
        assertThat(result.content()).contains("mujer");
        verifyNoInteractions(db);
    }

    private AggregatedResult mockResult(List<Product> products) {
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        return new AggregatedResult(products, Map.of(), Map.of(), facets, 0, 0);
    }

    private Product producto(String url, String nombre, String categoria, String genero) {
        return Product.builder()
                .sitio("Sitio")
                .nombre(nombre)
                .precio(1000)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("img")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Adidas")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .build();
    }
}

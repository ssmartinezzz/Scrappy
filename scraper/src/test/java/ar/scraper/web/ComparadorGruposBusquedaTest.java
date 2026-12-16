package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.aggregator.grouping.JaccardSimilarity;
import ar.scraper.aggregator.grouping.ProductIdentity;
import ar.scraper.catalog.PreciosExternosPort;
import ar.scraper.model.Product;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ComparadorController — /api/grupos?q= searches by words over whole groups")
class ComparadorGruposBusquedaTest {

    private ComparadorController endpoints;

    @BeforeEach
    void setUp() {
        ScraperService service = mock(ScraperService.class);
        endpoints = new ComparadorController(service, mock(PreciosExternosPort.class),
                new CatalogoDerivadoCache(service, new GroupingService(new ProductIdentity(), new JaccardSimilarity())));
        List<Product> productos = List.of(
                producto("a", "Zapatilla Nike Pegasus Trail Negro", "Zapatilla"),
                producto("b", "Zapatilla Nike Pegasus Trail", "Zapatilla"),
                producto("a", "Remera Topper Training Basica", "Remera"),
                producto("b", "Remera Topper Training Basica", "Remera"));
        when(service.getLastResult()).thenReturn(new AggregatedResult(productos, Map.of(), Map.of(),
                ResultAggregator.calcularFacets(productos), 100, 100));
    }

    private static Product producto(String sitio, String nombre, String categoria) {
        return Product.builder().sitio(sitio).nombre(nombre).precio(100).url("https://" + sitio + "/" + nombre.hashCode())
                .imagenUrl("img").categoria(categoria).genero("unisex").talles(List.of()).rubro("indumentaria").build();
    }

    private JsonNode buscar(String q) {
        return Wire.body(endpoints.grupos(q, null, null, null, 2, 0, 20)).path("data");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pegasus nike", "NIKE   trail", "negro pegasus", "pega"})
    @DisplayName("the group comes whole, with the store whose name omits a word")
    void wholeGroup(String q) {
        JsonNode grupos = buscar(q);

        assertThat(grupos).hasSize(1);
        assertThat(grupos.get(0).path("precios")).hasSize(2);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    @DisplayName("a blank query does not filter")
    void blankQuery(String q) {
        assertThat(buscar(q)).hasSize(2);
    }

    @Test
    @DisplayName("words that no single offer holds together match nothing")
    void noOfferHoldsThemAll() {
        assertThat(buscar("nike topper")).isEmpty();
    }
}

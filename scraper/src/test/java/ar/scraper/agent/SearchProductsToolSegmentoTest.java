package ar.scraper.agent;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.Facets;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.web.ScraperService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("SearchProductsTool — segmento")
class SearchProductsToolSegmentoTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SUB = "almacenamiento/nvme";
    private static final String UN_TERA = "almacenamiento/nvme/1tb";
    private static final String DOS_TERAS = "almacenamiento/nvme/2tb";

    private SearchProductsTool tool;

    @BeforeEach
    void setUp() {
        ScraperService service = mock(ScraperService.class);
        var facets = new Facets(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        List<Product> productos = List.of(
                ssd("https://a.com/1", "SSD Kingston 1TB", hoja(UN_TERA, "1 TB")),
                ssd("https://a.com/2", "SSD Kingston 2TB", hoja(DOS_TERAS, "2 TB")),
                ssd("https://a.com/3", "SSD Kingston sin capacidad", null));
        when(service.getLastResult()).thenReturn(new AggregatedResult(productos, Map.of(), Map.of(), facets, 0, 0));
        tool = new SearchProductsTool(service);
    }

    private static SegmentoRef hoja(String slug, String capacidad) {
        return new SegmentoRef(slug, "Almacenamiento · NVMe · " + capacidad, "", List.of(
                new SegmentoRef.Nodo("almacenamiento", "Almacenamiento"),
                new SegmentoRef.Nodo(SUB, "Almacenamiento · NVMe"),
                new SegmentoRef.Nodo(slug, "Almacenamiento · NVMe · " + capacidad)));
    }

    private static Product ssd(String url, String nombre, SegmentoRef segmento) {
        return Product.builder().sitio("Sitio").nombre(nombre).precio(1000).url(url).imagenUrl("img")
                .categoria("Almacenamiento").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("Kingston").rubro("tecnologia").senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY).segmento(segmento).build();
    }

    private ToolResult buscar(String json) throws Exception {
        return tool.execute(MAPPER.readTree(json));
    }

    private static List<String> urls(ToolResult result) throws Exception {
        List<String> out = new ArrayList<>();
        for (JsonNode n : MAPPER.readTree(result.content())) out.add(n.path("url").asText());
        return out;
    }

    @Test
    @DisplayName("a leaf slug keeps only that leaf, and is a criterion on its own")
    void leafSlugKeepsOnlyTheLeaf() throws Exception {
        ToolResult result = buscar("{\"segmento\":\"" + UN_TERA + "\"}");

        assertThat(result.isError()).isFalse();
        assertThat(urls(result)).containsExactly("https://a.com/1");
        assertThat(MAPPER.readTree(result.content()).get(0).path("segmento").asText()).isEqualTo(UN_TERA);
    }

    @Test
    @DisplayName("an inner node keeps every descendant and never a product without a segment")
    void innerNodeKeepsDescendants() throws Exception {
        assertThat(urls(buscar("{\"segmento\":\"" + SUB + "\"}")))
                .containsExactlyInAnyOrder("https://a.com/1", "https://a.com/2");
    }

    @Test
    @DisplayName("the slug is trimmed and case-insensitive, and combines with the other criteria")
    void slugNormalizedAndCombined() throws Exception {
        assertThat(urls(buscar("{\"segmento\":\"  Almacenamiento/NVMe/1TB \"}"))).containsExactly("https://a.com/1");
        assertThat(urls(buscar("{\"segmento\":\"" + SUB + "\",\"query\":\"2tb\"}"))).containsExactly("https://a.com/2");
    }

    @Test
    @DisplayName("an unknown slug is an error that lists the valid slugs of its category, not an empty answer")
    void unknownSlugListsTheValidOnes() throws Exception {
        ToolResult result = buscar("{\"segmento\":\"almacenamiento/nvme/4tb\"}");

        assertThat(result.isError()).isTrue();
        assertThat(result.content()).contains("almacenamiento/nvme/4tb")
                .contains("almacenamiento", SUB, UN_TERA, DOS_TERAS);
    }

    @Test
    @DisplayName("an unknown category falls back to listing the categories")
    void unknownCategoryListsCategories() throws Exception {
        ToolResult result = buscar("{\"segmento\":\"monitores\"}");

        assertThat(result.isError()).isTrue();
        assertThat(result.content()).contains("las categorías son: almacenamiento.");
    }

    @Test
    @DisplayName("the schema declares segmento and the unknown-key message lists it")
    void schemaDeclaresIt() throws Exception {
        assertThat(tool.spec().paramsSchema().path("properties").has("segmento")).isTrue();
        assertThat(buscar("{\"query\":\"ssd\",\"foo\":1}").content()).contains("segmento");
    }
}

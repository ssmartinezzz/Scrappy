package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.aggregator.grouping.JaccardSimilarity;
import ar.scraper.aggregator.grouping.ProductIdentity;
import ar.scraper.catalog.PreciosExternosPort;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Comparador multi-sitio")
@Story("Segmento")
@DisplayName("ComparadorController — /api/grupos?segmento= and the segment of rows and groups")
class ComparadorGruposSegmentoTest {

    private static final String CATEGORIA = "almacenamiento";
    private static final String SUB = "almacenamiento/nvme";
    private static final String UN_TERA = "almacenamiento/nvme/1tb";
    private static final String DOS_TERAS = "almacenamiento/nvme/2tb";
    private static final String NOMBRE = "SSD Kingston NV2 NVMe M.2";

    private ScraperService service;
    private ComparadorController endpoints;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        endpoints = new ComparadorController(service, mock(PreciosExternosPort.class),
                new CatalogoDerivadoCache(service, new GroupingService(new ProductIdentity(), new JaccardSimilarity())));
    }

    private static SegmentoRef hoja(String slug, String etiqueta) {
        return new SegmentoRef(slug, etiqueta, "", List.of(
                new SegmentoRef.Nodo(CATEGORIA, "Almacenamiento"),
                new SegmentoRef.Nodo(SUB, "Almacenamiento · NVMe"),
                new SegmentoRef.Nodo(slug, etiqueta)));
    }

    private static Product ssd(String sitio, double precio, SegmentoRef segmento) {
        return Product.builder().sitio(sitio).nombre(NOMBRE).precio(precio).url("https://" + sitio + "/" + precio)
                .imagenUrl("img").categoria("Almacenamiento").genero("unisex").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("Kingston").rubro("tecnologia").senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1).subCategoria("nvme")
                .visual(Product.VisualAttrs.EMPTY).segmento(segmento).build();
    }

    private void publicar(Product... productos) {
        List<Product> lista = new java.util.ArrayList<>(List.of(productos));
        lista.sort(Comparator.comparingDouble(Product::precio));
        when(service.getLastResult()).thenReturn(new AggregatedResult(List.copyOf(lista),
                Map.of(), Map.of(), ResultAggregator.calcularFacets(lista),
                lista.get(0).precio(), lista.get(lista.size() - 1).precio()));
    }

    private void publicarUnGrupoMixto() {
        publicar(ssd("a", 100, hoja(UN_TERA, "Almacenamiento · NVMe · 1 TB")),
                ssd("b", 110, hoja(UN_TERA, "Almacenamiento · NVMe · 1 TB")),
                ssd("c", 200, hoja(DOS_TERAS, "Almacenamiento · NVMe · 2 TB")));
    }

    private JsonNode consultar(String segmento) {
        return Wire.body(endpoints.grupos(null, null, null, null, 2, 0, 20, null, segmento));
    }

    @Test
    @DisplayName("a leaf slug keeps only the members of that leaf, and the group needs two sites to survive")
    void leafKeepsItsMembersAndNeedsTwoSites() {
        publicarUnGrupoMixto();

        JsonNode uno = consultar(UN_TERA);

        assertThat(uno.path("data")).hasSize(1);
        assertThat(uno.path("data").get(0).path("precios")).hasSize(2);
        assertThat(uno.path("data").get(0).path("precioMax").asDouble()).isEqualTo(110);
        assertThat(consultar(DOS_TERAS).path("data")).isEmpty();
    }

    @Test
    @DisplayName("an inner node keeps every descendant, and an absent, blank or unknown slug behaves like the others")
    void innerNodeAndEdgeSlugs() {
        publicarUnGrupoMixto();

        assertThat(consultar(SUB).path("data").get(0).path("precios")).hasSize(3);
        assertThat(consultar(null).path("data").get(0).path("precios")).hasSize(3);
        assertThat(consultar("  ").path("data").get(0).path("precios")).hasSize(3);
        assertThat(consultar("  Almacenamiento/NVMe/1TB ").path("data").get(0).path("precios")).hasSize(2);
        assertThat(consultar("no/existe").path("data")).isEmpty();
    }

    @Test
    @DisplayName("each price carries the segment of its product and the group carries the deepest node they share")
    void rowsAndGroupsCarryTheirSegment() {
        publicarUnGrupoMixto();

        JsonNode mixto = consultar(null).path("data").get(0);
        JsonNode filtrado = consultar(UN_TERA).path("data").get(0);

        assertThat(mixto.path("precios").get(0).path("segmento").path("slug").asText()).isEqualTo(UN_TERA);
        assertThat(mixto.path("precios").get(2).path("segmento").path("slug").asText()).isEqualTo(DOS_TERAS);
        assertThat(mixto.path("segmento").path("slug").asText()).isEqualTo(SUB);
        assertThat(mixto.path("segmento").path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe");
        assertThat(filtrado.path("segmento").path("slug").asText()).isEqualTo(UN_TERA);
    }

    @Test
    @DisplayName("a group whose products have no segment omits the field instead of inventing one")
    void noSegmentOmitted() {
        publicar(ssd("a", 100, null), ssd("b", 110, null));

        JsonNode grupo = consultar(null).path("data").get(0);

        assertThat(grupo.has("segmento")).isFalse();
        assertThat(grupo.path("precios").get(0).has("segmento")).isFalse();
    }
}

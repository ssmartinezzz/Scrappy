package ar.scraper.web;

import ar.scraper.web.support.Wire;
import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.aggregator.grouping.JaccardSimilarity;
import ar.scraper.aggregator.grouping.ProductIdentity;
import ar.scraper.catalog.PreciosExternosPort;
import ar.scraper.model.Product;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Comparador multi-sitio")
@Story("Filtro por sitio")
@DisplayName("ComparadorController — /api/grupos?sitio=")
class ComparadorGruposSitioTest {

    private ScraperService service;
    private ComparadorController endpoints;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        endpoints = new ComparadorController(service, mock(PreciosExternosPort.class),
                new CatalogoDerivadoCache(service, new GroupingService(new ProductIdentity(), new JaccardSimilarity())));
    }

    private static Product producto(String sitio, String nombre, double precio) {
        return Product.builder()
                .sitio(sitio)
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://" + sitio + "/" + nombre.hashCode() + precio)
                .imagenUrl("img")
                .categoria("Zapatilla")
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
                .subCategoria("")
                .visual(Product.VisualAttrs.EMPTY)
                .build();
    }

    private void publicar(Product... productos) {
        List<Product> lista = new ArrayList<>(List.of(productos));
        lista.sort(Comparator.comparingDouble(Product::precio));
        when(service.getLastResult()).thenReturn(new AggregatedResult(List.copyOf(lista),
                Map.of(), Map.of(), ResultAggregator.calcularFacets(lista),
                lista.get(0).precio(), lista.get(lista.size() - 1).precio()));
    }

    private JsonNode consultar(String sitio, int minSitios) {
        ResponseEntity<?> resp = endpoints.grupos(null, sitio, null, null, minSitios, 0, 20);
        return Wire.body(resp);
    }

    private void publicarCatalogoDeTresArticulos() {
        publicar(
                producto("freres", "Nike Air Force Blanco", 50000),
                producto("midway", "Nike Air Force Negro", 55000),
                producto("midway", "Nike Superstar Retro Azul", 60000),
                producto("vcp",    "Nike Superstar Retro Verde", 62000),
                producto("freres", "Nike Gazelle Clasica Roja", 70000),
                producto("vcp",    "Nike Gazelle Clasica Gris", 72000));
    }

    private static List<String> nombresDe(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.path("data").forEach(g -> out.add(g.path("nombre").asText()));
        return out;
    }

    @Test
    @DisplayName("deja solo los grupos que incluyen ese sitio")
    void dejaSoloLosGruposQueIncluyenEseSitio() {
        publicarCatalogoDeTresArticulos();

        JsonNode body = consultar("freres", 2);

        assertThat(nombresDe(body))
                .allSatisfy(n -> assertThat(n).doesNotContain("Superstar"))
                .hasSize(2);
        assertThat(body.path("page").path("total").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("otro sitio devuelve otro subconjunto — no es que filtre siempre igual")
    void otroSitioDevuelveOtroSubconjunto() {
        publicarCatalogoDeTresArticulos();

        assertThat(nombresDe(consultar("vcp", 2)))
                .allSatisfy(n -> assertThat(n).doesNotContain("Air Force"))
                .hasSize(2);
        assertThat(nombresDe(consultar("midway", 2)))
                .allSatisfy(n -> assertThat(n).doesNotContain("Gazelle"))
                .hasSize(2);
    }

    @Test
    @DisplayName("es case-insensitive, igual que los filtros de categoria y rubro")
    void esCaseInsensitive() {
        publicarCatalogoDeTresArticulos();

        assertThat(consultar("FRERES", 2).path("page").path("total").asInt())
                .isEqualTo(consultar("freres", 2).path("page").path("total").asInt())
                .isEqualTo(2);
    }

    @Test
    @DisplayName("un sitio inexistente devuelve cero grupos, no el catálogo entero")
    void sitioInexistenteDevuelveCero() {
        publicarCatalogoDeTresArticulos();

        JsonNode body = consultar("no-existe", 2);
        assertThat(body.path("page").path("total").asInt()).isZero();
        assertThat(body.path("data")).isEmpty();
    }

    @Test
    @DisplayName("sin sitio (null o en blanco) no filtra nada")
    void sinSitioNoFiltra() {
        publicarCatalogoDeTresArticulos();

        assertThat(consultar(null, 2).path("page").path("total").asInt()).isEqualTo(3);
        assertThat(consultar("", 2).path("page").path("total").asInt()).isEqualTo(3);
        assertThat(consultar("   ", 2).path("page").path("total").asInt()).isEqualTo(3);
    }

    @Test
    @DisplayName("se combina con minSitios en vez de anularlo")
    void seCombinaConMinSitios() {
        publicar(
                producto("freres", "Nike Air Force Blanco", 50000),
                producto("midway", "Nike Air Force Negro", 55000),
                producto("freres", "Nike Pegasus Running", 80000));

        assertThat(consultar("freres", 2).path("page").path("total").asInt())
                .as("con minSitios=2 solo pasa el articulo que esta en dos sitios")
                .isEqualTo(1);
        assertThat(consultar("freres", 1).path("page").path("total").asInt())
                .as("con minSitios=1 pasan los dos articulos de freres")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("el total refleja el filtro: se aplica ANTES de recortar la página")
    void elTotalReflejaElFiltroNoElCatalogoCompleto() {
        publicarCatalogoDeTresArticulos();

        ResponseEntity<?> resp = endpoints.grupos(null, "freres", null, null, 2, 0, 1);
        JsonNode body = Wire.body(resp);

        assertThat(body.path("page").path("total").asInt()).as("total filtrado, no 3").isEqualTo(2);
        assertThat(body.path("data")).hasSize(1);
    }

    @Test
    @DisplayName("sin catálogo en memoria sigue devolviendo 204")
    void sinCatalogoDevuelve204() {
        when(service.getLastResult()).thenReturn(null);
        assertThat(endpoints.grupos(null, "freres", null, null, 2, 0, 20).getStatusCode().value())
                .isEqualTo(204);
    }
}

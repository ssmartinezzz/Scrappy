package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.api.ApiException;
import ar.scraper.model.Product;
import ar.scraper.model.Product.MlScore;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("MarcasPicksController — deporte filter on /api/mejores and /api/mejores/picks")
class MarcasPicksDeporteTest {

    private ScraperService service;
    private MarcasPicksController controller;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        controller = ar.scraper.web.support.MarcasPicksDePrueba.controller(service, new CatalogoDerivadoCache(service, mock(GroupingService.class)));
    }

    private static Product p(String url, String categoria, String deporte, String sub) {
        return Product.builder()
                .sitio("Sitio").nombre("Producto " + url).precio(1000).url(url).imagenUrl("img")
                .categoria(categoria).genero("unisex").talles(List.of())
                .ml(new MlScore(10, "", false, "estable", 10))
                .marca("Marca").rubro("indumentaria").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria(sub).deporte(deporte).build();
    }

    private AggregatedResult catalogo() {
        List<Product> ps = new ArrayList<>();
        for (int i = 0; i < 5; i++) ps.add(p("https://s/run" + i, "Calza", "running", i < 2 ? "térmica" : ""));
        for (int i = 0; i < 3; i++) ps.add(p("https://s/fut" + i, "Calza", "futbol", ""));
        ps.add(p("https://s/none", "Calza", "", ""));
        ps.add(p("https://s/null", "Calza", null, ""));
        ps.add(p("https://s/remera", "Remera", "", ""));
        return new AggregatedResult(ps, Map.of("Sitio", ps.size()), Map.of(), ResultAggregator.calcularFacets(ps), 0, 0);
    }

    private JsonNode picks(String sub, String deporte) {
        return Wire.data(controller.picksDeCategoria("Calza", "indumentaria", null, null, sub, deporte, null, null, 50));
    }

    @Test
    @DisplayName("/mejores lists the sports present in each category with their counts, most products first, and omits the field when there are none")
    void listaDeDeportes() {
        when(service.getLastResult()).thenReturn(catalogo());

        JsonNode calza = null;
        JsonNode remera = null;
        for (JsonNode c : Wire.data(controller.mejoresPorCategoria("indumentaria"))) {
            if ("Calza".equals(c.path("categoria").asText())) calza = c;
            if ("Remera".equals(c.path("categoria").asText())) remera = c;
        }

        assertThat(calza.path("count").asInt()).isEqualTo(7);
        assertThat(calza.path("deportes")).hasSize(2);
        assertThat(calza.path("deportes").get(0).path("valor").asText()).isEqualTo("running");
        assertThat(calza.path("deportes").get(0).path("count").asInt()).isEqualTo(5);
        assertThat(calza.path("deportes").get(1).path("valor").asText()).isEqualTo("futbol");
        assertThat(calza.path("deportes").get(1).path("count").asInt()).isEqualTo(3);
        assertThat(remera.has("deportes")).isFalse();
    }

    @Test
    @DisplayName("without the param the products the policy vetoes stay out, with it that sport comes back, and the total is the filtered count")
    void filtraPorDeporte() {
        when(service.getLastResult()).thenReturn(catalogo());

        JsonNode sinFiltro = picks(null, null);
        assertThat(sinFiltro.path("total").asInt()).isEqualTo(7);
        assertThat(sinFiltro.path("picks")).noneSatisfy(n -> assertThat(n.path("url").asText()).startsWith("https://s/fut"));
        JsonNode running = picks(null, "running");
        assertThat(running.path("total").asInt()).isEqualTo(5);
        assertThat(running.path("picks")).hasSize(5).allSatisfy(n -> assertThat(n.path("url").asText()).startsWith("https://s/run"));
        JsonNode futbol = picks(null, "futbol");
        assertThat(futbol.path("total").asInt()).isEqualTo(3);
        assertThat(futbol.path("picks")).allSatisfy(n -> assertThat(n.path("url").asText()).startsWith("https://s/fut"));
        assertThat(picks(null, "RUNNING").path("total").asInt()).isEqualTo(5);
        assertThat(picks(null, "golf").path("total").asInt()).isZero();
    }

    @Test
    @DisplayName("the sport combines with the sub filter instead of replacing it")
    void combinaConLaSub() {
        when(service.getLastResult()).thenReturn(catalogo());

        JsonNode d = picks("térmica", "running");
        assertThat(d.path("total").asInt()).isEqualTo(2);
        assertThat(picks("térmica", "futbol").path("total").asInt()).isZero();
    }

    @Test
    @DisplayName("an unknown sport is a 400 like in the catalog, not an empty page")
    void deporteDesconocido() {
        when(service.getLastResult()).thenReturn(catalogo());

        assertThatThrownBy(() -> picks(null, "surf"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}

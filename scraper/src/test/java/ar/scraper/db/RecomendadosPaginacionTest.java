package ar.scraper.db;

import ar.scraper.web.support.Wire;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import ar.scraper.model.Product.MlScore;
import ar.scraper.model.Product.SenalFinanciacion;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.web.RecomendadosController;
import ar.scraper.web.ScraperService;
import ar.scraper.web.support.SujetoDePrueba;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Mejores Picks / Recomendados")
@Story("Recomendados pagination bounds")
@DisplayName("RecomendadosController — Recomendados: un `page` fuera de rango no tira 500")
class RecomendadosPaginacionTest extends PostgresTestBase {

    private ScraperService service;
    private RecomendadosController controller;

    private Product producto(String url) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto " + url)
                .precio(1000)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("img")
                .categoria("Medias")
                .genero("hombre")
                .talles(List.of())
                .ml(MlScore.EMPTY)
                .marca("Marca")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .build();
    }

    private void catalogoDeTreinta() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            productos.add(producto("https://t/p" + i));
        }
        AggregatedResult result = mock(AggregatedResult.class);
        when(result.productos()).thenReturn(productos);
        when(service.getLastResult()).thenReturn(result);
    }

    @AfterEach
    void limpiarContextoDeSeguridad() {
        SujetoDePrueba.salir();
    }

    @BeforeEach
    @Step("Wire RecomendadosController with a real DatabaseService and mocked collaborators")
    void setUp() {
        DatabaseService db = TestDatabaseServices.create(dataSource());
        service = mock(ScraperService.class);
        RecommendationService recommendationService = new RecommendationService();

        SujetoDePrueba.entrar(dataSource(), "ADMIN");

        controller = new RecomendadosController(service, db.feedback(), recommendationService,
                new ar.scraper.security.ActorResolver());
    }

    @Test
    @DisplayName("page=0 es la primera página y no tira IndexOutOfBounds")
    void pageCeroEsLaPrimeraPagina() {
        catalogoDeTreinta();

        assertThatCode(() -> controller.recomendados(0, 24, null, null))
                .doesNotThrowAnyException();

        ResponseEntity<?> resp = controller.recomendados(0, 24, null, null);
        assertThat(Wire.data(resp)).hasSize(24);
        assertThat(Wire.page(resp).get("number").asInt()).isZero();
    }

    @Test
    @DisplayName("un page negativo se acota igual que el cero")
    void pageNegativoNoRevienta() {
        catalogoDeTreinta();

        ResponseEntity<?> resp = controller.recomendados(-5, 24, null, null);

        assertThat(Wire.data(resp)).hasSize(24);
        assertThat(Wire.page(resp).get("number").asInt()).isZero();
    }

    @Test
    @DisplayName("la paginación es base 0: page=0 es la primera y page=1 la segunda")
    void laPaginacionEsBaseCero() {
        catalogoDeTreinta();

        assertThat(Wire.data(controller.recomendados(0, 24, null, null))).hasSize(24);
        assertThat(Wire.data(controller.recomendados(1, 24, null, null))).hasSize(6);
    }

    @Test
    @DisplayName("un size <= 0 se acota por el otro extremo del rango")
    void sizeNoPositivoNoRevienta() {
        catalogoDeTreinta();

        assertThat(Wire.data(controller.recomendados(0, 0, null, null))).hasSize(1);
        assertThat(Wire.data(controller.recomendados(0, -1, null, null))).hasSize(1);
    }

    @Test
    @DisplayName("una página más allá del final es vacía, no un error")
    void pageMasAllaDelFinalEsVacia() {
        catalogoDeTreinta();

        ResponseEntity<?> resp = controller.recomendados(99, 24, null, null);

        assertThat(Wire.data(resp)).isEmpty();
        assertThat(Wire.page(resp).get("total").asInt()).isEqualTo(30);
    }
}

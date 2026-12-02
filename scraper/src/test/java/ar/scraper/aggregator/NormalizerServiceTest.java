package ar.scraper.aggregator;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation & Grouping")
@Feature("Normalizer Orchestration")
@DisplayName("NormalizerService — gymrat tagging orchestration + legacy-ctor defaults")
class NormalizerServiceTest {

    private final NormalizerService service = NormalizerServiceTestFactory.create();

    @Test
    void productLegacyConstructorDefaultsSubCategoriaToEmpty() {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Nombre")
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria("Remera")
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
        assertThat(p.subCategoria()).isEqualTo("");
    }

    @Step("Normalize product: {nombre} / {marca} / {categoria}")
    private Product normalizarUno(String nombre, String marca, String categoria) {
        Product in = Product.builder()
                .sitio("Freres")
                .nombre(nombre)
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria(categoria)
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .build();
        return service.normalizar(List.of(in)).get(0);
    }

    @Test
    void gymratMarcaDeportivaSinKeywordEsGymrat() {
        assertThat(normalizarUno("Remera Sportswear", "Nike", "Remera").gymrat()).isTrue();
        assertThat(normalizarUno("Buzo Reverse Weave", "Champion", "Buzo").gymrat()).isTrue();
        assertThat(normalizarUno("Campera Rival Fleece", "Under Armour", "Campera").gymrat()).isTrue();
    }

    @Test
    void gymratMarcaNoDeportivaSinKeywordNoEsGymrat() {
        assertThat(normalizarUno("Remera Oversize Básica", "Lacoste", "Remera").gymrat()).isFalse();
    }

    @Test
    void gymratGuardCalzadoGanaSobreMarca() {
        assertThat(normalizarUno("Zapatillas Air Max", "Nike", "Zapatilla Running").gymrat()).isFalse();
    }

    @Test
    void normalizarProductoPreservesVisualAttrs() {
        Product.VisualAttrs visual = new Product.VisualAttrs("oversize", "liso", "cuello redondo", "blanco");
        Product in = Product.builder()
                .sitio("Freres")
                .nombre("Remera con visual")
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria("Remera")
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visual)
                .build();

        Product out = service.normalizar(List.of(in)).get(0);

        assertThat(out.visual()).isEqualTo(visual);
    }

    @Test
    void clubKitGetsTheSportAndKeepsItsGarmentCategory() {
        Product out = normalizarUno("Camiseta adidas Titular Boca Juniors 26/27 de Hombre", "adidas", "Remera");

        assertThat(out.deporte()).isEqualTo("futbol");
        assertThat(out.categoria()).isEqualTo("Remera");
    }

    @Test
    void everydayGarmentHasNoSport() {
        assertThat(normalizarUno("Remera Timberland Kennebec River Tree", "Timberland", "Remera").deporte()).isEmpty();
    }
}

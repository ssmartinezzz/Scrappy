package ar.scraper.outfits;

import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.model.Product;
import ar.scraper.model.Product.MlScore;
import ar.scraper.model.Product.SenalFinanciacion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Feedback on a product without a brand reaches only that product")
class FeedbackSinMarcaTest {

    private final RecommendationService service = new RecommendationService();

    private static Product producto(String url, String marca, String categoria) {
        return Product.builder()
                .sitio("Sitio").nombre(url).precio(1000).precioOriginal(null)
                .url(url).imagenUrl("img").categoria(categoria).genero("hombre")
                .talles(List.of()).ml(MlScore.EMPTY).marca(marca).rubro("indumentaria")
                .gymrat(false).marcaPremium(false).senal(Product.SenalCompra.EMPTY)
                .finan(SenalFinanciacion.EMPTY).cantidadUnidades(1).subCategoria("")
                .build();
    }

    private final Product sinMarcaA = producto("https://t/remera-a", "", "Remera");
    private final Product sinMarcaB = producto("https://t/remera-b", null, "Remera");
    private final Product nikeA = producto("https://t/nike-a", "Nike", "Remera");
    private final Product nikeB = producto("https://t/nike-b", "Nike", "Remera");
    private final List<Product> catalogo = List.of(sinMarcaA, sinMarcaB, nikeA, nikeB);

    private List<Product> rankCon(String url, boolean liked) {
        var modelo = FeedbackModels.build(
                List.of(new OutfitItemRow("catalog", url, liked, "catalog")), catalogo, Set.of());
        return service.rank(catalogo, modelo);
    }

    @Test
    void dislikingAnUnbrandedProductHidesOnlyThatProduct() {
        assertThat(rankCon(sinMarcaA.url(), false))
                .doesNotContain(sinMarcaA)
                .contains(sinMarcaB, nikeA, nikeB);
    }

    @Test
    void dislikingABrandedProductStillHidesItsWholeBrandAndCategory() {
        assertThat(rankCon(nikeA.url(), false))
                .doesNotContain(nikeA, nikeB)
                .contains(sinMarcaA, sinMarcaB);
    }

    @Test
    void likingAnUnbrandedProductBoostsOnlyThatProduct() {
        var modelo = FeedbackModels.build(
                List.of(new OutfitItemRow("catalog", sinMarcaA.url(), true, "catalog")), catalogo, Set.of());

        assertThat(modelo.boostLikeCount()).containsOnlyKeys(OutfitService.FeedbackModel.keyOf(sinMarcaA));
        assertThat(OutfitService.FeedbackModel.keyOf(sinMarcaA))
                .isNotEqualTo(OutfitService.FeedbackModel.keyOf(sinMarcaB));
    }
}

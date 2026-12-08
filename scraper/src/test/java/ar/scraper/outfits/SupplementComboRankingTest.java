package ar.scraper.outfits;

import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplements / Style")
@Story("Supplement value ranking")
@DisplayName("SupplementCombo — pick ranking by price per unit")
class SupplementComboRankingTest {

    private OutfitService outfitService;

    private static final Set<String> PROTEINA = Set.of("Proteína en Polvo");

    @BeforeEach
    void setUp() {
        outfitService = new OutfitService(new RecommendationService());
    }

    @Test
    void picksBestPricePerKilo() {
        var chico  = suplemento("Whey Chico 1kg", 10000, "");
        var grande = suplemento("Whey Grande 2kg", 16000, "");

        var pick = pick(List.of(chico, grande));

        assertThat(pick.nombre()).isEqualTo("Whey Grande 2kg");
    }

    @Test
    void comparesGramsAgainstKilos() {
        var lb  = suplemento("Whey Importada 908 gr", 9000, "");
        var kg  = suplemento("Whey Nacional 1 kg", 9500, "");

        var pick = pick(List.of(lb, kg));

        assertThat(pick.nombre()).isEqualTo("Whey Nacional 1 kg");
    }

    @Test
    void preferredBrandStillOutranksValue() {
        var ena      = suplemento("Whey ENA 1kg", 20000, "ENA");
        var generica = suplemento("Whey Generica 2kg", 10000, "");

        var pick = pick(List.of(ena, generica));

        assertThat(pick.marca()).isEqualTo("ENA");
    }

    @Test
    void preferredBrandsHaveNoRankAmongThemselves() {
        var xtrenght = suplemento("Whey Xtrenght 2kg", 10000, "Xtrenght");
        var star     = suplemento("Whey Star 1kg", 20000, "Star Nutrition");
        var gold     = suplemento("Whey Gold 1kg", 20000, "Gold Nutrition");
        var ena      = suplemento("Whey ENA 1kg", 20000, "ENA");

        assertThat(pick(List.of(xtrenght, star, gold, ena)).marca()).isEqualTo("Xtrenght");

        var enaBarata = suplemento("Whey ENA 4kg", 20000, "ENA");
        assertThat(pick(List.of(xtrenght, star, gold, enaBarata)).marca()).isEqualTo("ENA");
    }
    @Test
    void ranksByValueWithinThePreferredBrand() {
        var enaCara   = suplemento("Whey ENA Chica 1kg", 20000, "ENA");
        var enaBarata = suplemento("Whey ENA Grande 2kg", 30000, "ENA");

        var pick = pick(List.of(enaCara, enaBarata));

        assertThat(pick.nombre()).isEqualTo("Whey ENA Grande 2kg");
    }

    @Test
    void doesNotCompareAcrossUnitFamilies() {
        var caps120 = suplemento("Creatina 120 caps", 3000, "");
        var caps60  = suplemento("Creatina 60 caps", 2000, "");
        var polvo   = suplemento("Creatina 300 g", 6000, "");

        List<OutfitService.SupplementPick> combo =
                outfitService.armarComboSuplementos(List.of(caps120, caps60, polvo), 0, Set.of("Creatina"));

        assertThat(combo).hasSize(1);
        assertThat(combo.get(0).nombre()).isEqualTo("Creatina 120 caps");
    }

    @Test
    void fallsBackToMlScoreWhenNoSizeIsParseable() {
        var floja = suplemento("Whey Sin Datos Floja", 5000, "", 90);
        var buena = suplemento("Whey Sin Datos Buena", 5000, "", 10);

        var pick = pick(List.of(floja, buena));

        assertThat(pick.nombre()).isEqualTo("Whey Sin Datos Buena");
    }

    @Test
    void selectionIsDeterministicAcrossCalls() {
        var a = suplemento("Whey Alfa", 5000, "");
        var b = suplemento("Whey Beta", 5000, "");
        var c = suplemento("Whey Gamma", 5000, "");
        List<Product> catalogo = List.of(a, b, c);

        String primera = pick(catalogo).url();
        for (int i = 0; i < 20; i++) {
            assertThat(pick(catalogo).url()).isEqualTo(primera);
        }
    }

    private OutfitService.SupplementPick pick(List<Product> catalogo) {
        List<OutfitService.SupplementPick> combo =
                outfitService.armarComboSuplementos(catalogo, 0, PROTEINA);
        assertThat(combo).hasSize(1);
        return combo.get(0);
    }

    private Product suplemento(String nombre, double precio, String marca) {
        return suplemento(nombre, precio, marca, 50);
    }

    private Product suplemento(String nombre, double precio, String marca, int scoreP) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("Sitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test.com/" + nombre.replace(" ", "-"))
                .imagenUrl("img.jpg")
                .categoria("Suplemento")
                .genero("")
                .talles(List.of())
                .ml(new Product.MlScore(scoreP, "", false, "estable", 50))
                .marca(marca)
                .build());
    }
}

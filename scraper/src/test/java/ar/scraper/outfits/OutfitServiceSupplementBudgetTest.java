package ar.scraper.outfits;

import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.model.Product;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplements / Style")
@Story("Supplement budget")
@DisplayName("OutfitService — Supplement budget")
class OutfitServiceSupplementBudgetTest {

    private final OutfitService service = new OutfitService(new RecommendationService());

    private Product suplemento(String nombre, double precio, String marca) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria("Suplemento")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("suplementos")
                .gymrat(false)
                .build());
    }

    @Test
    void noBudgetOverloadDelegatesToZeroBudget() {
        Product whey = suplemento("Whey Protein 1kg", 99999, "ENA");
        Allure.parameter("presupuesto", 0);

        List<OutfitService.SupplementPick> noLimit = service.armarComboSuplementos(List.of(whey));
        List<OutfitService.SupplementPick> zeroBudget = service.armarComboSuplementos(List.of(whey), 0);

        assertThat(noLimit).isNotEmpty();
        assertThat(zeroBudget).isNotEmpty();
        assertThat(noLimit.get(0).precio()).isEqualTo(99999.0);
        assertThat(zeroBudget.get(0).precio()).isEqualTo(99999.0);
    }

    @Test
    void budgetZeroDoesNotFilterCandidates() {
        Product cheap = suplemento("Whey Protein Basica 1kg", 500, "");
        Product expensive = suplemento("Whey Isolate Premium 2kg", 50000, "ENA");
        Allure.parameter("presupuesto", 0);

        List<OutfitService.SupplementPick> combo = service.armarComboSuplementos(List.of(cheap, expensive), 0);

        assertThat(combo).hasSize(1);
        assertThat(combo.get(0).precio()).isEqualTo(50000.0);
    }

    @Test
    void budgetFiltersToAffordableCandidate() {
        Product cheap = suplemento("Whey Protein Basica 1kg", 1000, "");
        Product expensive = suplemento("Whey Isolate Pro 2kg", 50000, "");
        Allure.parameter("presupuesto", 2000);

        List<OutfitService.SupplementPick> combo = service.armarComboSuplementos(List.of(cheap, expensive), 2000);

        assertThat(combo).hasSize(1);
        assertThat(combo.get(0).precio()).isLessThanOrEqualTo(2000.0);
    }

    @Test
    void budgetExhaustedPicksCheapestAvailable() {
        Product whey = suplemento("Whey Protein 1kg", 3000, "");
        Product creatina = suplemento("Creatina Monohidratada 300g", 1000, "");
        Allure.parameter("presupuesto", 2000);

        List<OutfitService.SupplementPick> combo = service.armarComboSuplementos(List.of(whey, creatina), 2000);

        assertThat(combo).hasSize(2);
        assertThat(combo.stream().map(OutfitService.SupplementPick::tipo))
                .containsExactlyInAnyOrder("Proteína en Polvo", "Creatina");
    }

    @Test
    void budgetDecreasesAcrossSlots() {
        Product whey = suplemento("Whey Protein 1kg", 2000, "");
        Product creatina500 = suplemento("Creatina Monohidratada 300g", 500, "");
        Product creatina1500 = suplemento("Creatine Monohydrate 500g", 1500, "");
        Allure.parameter("presupuesto", 3000);

        List<OutfitService.SupplementPick> combo = service.armarComboSuplementos(
                List.of(whey, creatina500, creatina1500), 3000);

        assertThat(combo).hasSize(2);
        OutfitService.SupplementPick creatinaPick = combo.stream()
                .filter(p -> "Creatina".equals(p.tipo()))
                .findFirst().orElseThrow();
        assertThat(creatinaPick.precio()).isEqualTo(500.0);
    }

    @Test
    void noCandidatesForSubtipoSkipsSlot() {
        Product whey = suplemento("Whey Protein 1kg", 5000, "ENA");

        List<OutfitService.SupplementPick> combo = service.armarComboSuplementos(List.of(whey), 0);

        assertThat(combo).hasSize(1);
        assertThat(combo.get(0).tipo()).isEqualTo("Proteína en Polvo");
    }
}

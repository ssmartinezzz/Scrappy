package ar.scraper.outfits;

import ar.scraper.model.Product;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Outfit Building")
@Story("Builder")
@DisplayName("OutfitService — Budget-Aware Builder (MCKP)")
class OutfitServiceBuilderTest {

    private final RecommendationService recService = new RecommendationService();
    private final OutfitService service = new OutfitService(recService);

    private Product product(String nombre, double precio, String categoria,
                             String genero, String marca, int scoreP) {
        Product.MlScore ml = new Product.MlScore(scoreP, "", false, "estable", 50);
        return Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of())
                .ml(ml)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(true)
                .build();
    }

    private Product nonGymratProduct(String nombre, double precio, String categoria,
                                      String genero, String marca, int scoreP) {
        Product.MlScore ml = new Product.MlScore(scoreP, "", false, "estable", 50);
        return Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of())
                .ml(ml)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(false)
                .build();
    }

    @Test
    void fullOutfitAssembledWithinBudget() {
        Product buzo  = product("Buzo Nike",    15_000, "Buzo",  "hombre", "Nike",   10);
        Product short_ = product("Short Adidas", 10_000, "Short", "hombre", "Adidas", 20);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(buzo, short_),
                List.of("Buzo", "Short"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.slots()).hasSize(2);
        assertThat(result.totalEstimado()).isLessThanOrEqualTo(50_000);
        assertThat(result.noCumplePresupuesto()).isFalse();
        assertThat(result.categoriasVacias()).isEmpty();
        assertThat(result.categoriasSinPresupuesto()).isEmpty();
    }

    @Test
    void highestScoredCandidateSelectedPerCategory() {
        Product buzoA = product("Buzo A", 15_000, "Buzo", "hombre", "Nike", 10);
        Product buzoB = product("Buzo B", 14_000, "Buzo", "hombre", "Puma", 40);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(buzoA, buzoB),
                List.of("Buzo"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Buzo A");
    }

    @Test
    void topCandidateSkippedWhenExceedsRemainingBudget() {
        Allure.parameter("presupuesto", 45_000);
        Product short_        = product("Short Nike",     30_000, "Short", "hombre", "Nike",  0);
        Product buzoExpensive = product("Buzo Expensive", 20_000, "Buzo",  "hombre", "Nike",  5);
        Product buzoCheap     = product("Buzo Cheap",     10_000, "Buzo",  "hombre", "Puma", 30);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(short_, buzoExpensive, buzoCheap),
                List.of("Short", "Buzo"),
                45_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.totalEstimado()).isLessThanOrEqualTo(45_000);

        Optional<OutfitService.SlotPick> buzoPick = result.slots().stream()
                .filter(s -> "Buzo".equals(s.categoria())).findFirst();
        assertThat(buzoPick).isPresent();
        assertThat(buzoPick.get().nombre()).isEqualTo("Buzo Cheap");
    }

    @Test
    void noFitWhenBudgetInsufficient() {
        Allure.parameter("presupuesto", 5_000);
        Product buzo = product("Buzo Nike", 10_000, "Buzo", "hombre", "Nike", 10);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(buzo),
                List.of("Buzo"),
                5_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.slots()).isEmpty();
        assertThat(result.noCumplePresupuesto()).isTrue();
        assertThat(result.categoriasSinPresupuesto()).contains("Buzo");
    }

    @Test
    void vetoedProductExcludedFromSelection() {
        Product buzoNike = product("Buzo Nike", 15_000, "Buzo", "hombre", "Nike", 10);
        Product buzoPuma = product("Buzo Puma", 12_000, "Buzo", "hombre", "Puma", 30);

        OutfitService.FeedbackModel feedback = new OutfitService.FeedbackModel(
                Set.of("Nike|Buzo"), Map.of(), Set.of());

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(buzoNike, buzoPuma),
                List.of("Buzo"),
                50_000, "hombre",
                feedback);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Buzo Puma");
    }

    @Test
    void emptyCategoryAfterGenderFilterPopulatesCategoriasVacias() {
        Product zapatillaMujer = product("Zapatilla Nike Mujer", 30_000, "Zapatilla", "mujer", "Nike", 10);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(zapatillaMujer),
                List.of("Zapatilla"),
                100_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.categoriasVacias()).contains("Zapatilla");
        assertThat(result.slots()).isEmpty();
    }

    @Test
    void hombreRequestIncludesUnisexProducts() {
        Allure.parameter("genero", "hombre");
        Product buzoUnisex = product("Buzo Unisex", 15_000, "Buzo", "unisex", "Nike", 10);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(buzoUnisex),
                List.of("Buzo"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Buzo Unisex");
    }

    @Test
    void identicalInputsProduceIdenticalOutputs() {
        Product buzoA = product("Buzo A", 15_000, "Buzo", "hombre", "Nike", 10);
        Product buzoB = product("Buzo B", 12_000, "Buzo", "hombre", "Puma", 20);

        OutfitService.OutfitBuilderResult result1 = service.armarPorCategorias(
                List.of(buzoA, buzoB), List.of("Buzo"),
                50_000, "hombre", OutfitService.FeedbackModel.empty());
        OutfitService.OutfitBuilderResult result2 = service.armarPorCategorias(
                List.of(buzoA, buzoB), List.of("Buzo"),
                50_000, "hombre", OutfitService.FeedbackModel.empty());

        assertThat(result1.slots()).hasSize(1);
        assertThat(result2.slots()).hasSize(1);
        assertThat(result1.slots().get(0).url()).isEqualTo(result2.slots().get(0).url());
        assertThat(result1.totalEstimado()).isEqualTo(result2.totalEstimado());
    }

    @Test
    void poolCappedAtK20ForLargeCatalogCategory() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            productos.add(product("Buzo " + i, 15_000, "Buzo", "hombre", "Nike", i));
        }

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                productos, List.of("Buzo"),
                500_000, "hombre",
                OutfitService.FeedbackModel.empty());

        assertThat(result.slots()).hasSize(1);
        assertThat(result.totalEstimado()).isLessThanOrEqualTo(500_000);
        Set<String> top30Names = new HashSet<>();
        for (int i = 0; i < 30; i++) top30Names.add("Buzo " + i);
        assertThat(top30Names).contains(result.slots().get(0).nombre());
    }

    @Test
    void gymratGate_nonGymratTorsoExcluded() {
        Product p1 = nonGymratProduct("Remera NonGym", 10_000, "Remera", "hombre", "Nike", 10);
        Product p2 = product("Remera GymRat", 10_000, "Remera", "hombre", "Puma", 30);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(p1, p2), List.of("Remera"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Remera GymRat");
    }

    @Test
    void gymratGate_piernasNonGymratExcluded() {
        Product p1 = nonGymratProduct("Short NonGym", 8_000, "Short", "hombre", "Nike", 10);
        Product p2 = product("Short GymRat", 8_000, "Short", "hombre", "Puma", 30);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(p1, p2), List.of("Short"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Short GymRat");
    }

    @Test
    void gymratGate_calzadoNotFiltered() {
        Product p1 = nonGymratProduct("Zapatilla NonGym", 20_000, "Zapatilla", "hombre", "Nike", 10);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(p1), List.of("Zapatilla"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Zapatilla NonGym");
    }

    @Test
    void shuffleProducesVariety() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            productos.add(product("Remera " + i, 10_000 + i * 100, "Remera", "hombre", "Brand" + i, i));
        }

        Set<String> seen = new HashSet<>();
        for (int call = 0; call < 50; call++) {
            OutfitService.OutfitBuilderResult r = service.armarPorCategorias(
                    productos, List.of("Remera"),
                    500_000, "hombre",
                    OutfitService.FeedbackModel.empty(), Set.of(), false);
            if (!r.slots().isEmpty()) {
                seen.add(r.slots().get(0).url());
            }
        }
        assertThat(seen.size()).isGreaterThan(1);
    }

    @Test
    void excluirUrls_excludedUrlNotSelected() {
        Product p1 = product("Remera Top", 10_000, "Remera", "hombre", "Nike", 5);
        Product p2 = product("Remera Low", 10_000, "Remera", "hombre", "Puma", 40);

        String excludedUrl = p1.url();
        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(p1, p2), List.of("Remera"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(excludedUrl), false);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).url()).isNotEqualTo(excludedUrl);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Remera Low");
    }

    @Test
    void calcularMinimoBudget_returnsSum() {
        Product remera1 = product("Remera Cheap", 8_000,  "Remera", "hombre", "Nike", 20);
        Product remera2 = product("Remera Exp",   15_000, "Remera", "hombre", "Puma", 10);
        Product short1  = product("Short Cheap",  5_000,  "Short",  "hombre", "Nike", 20);
        Product short2  = product("Short Exp",    12_000, "Short",  "hombre", "Puma", 10);

        Allure.parameter("presupuesto", 1);
        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(remera1, remera2, short1, short2),
                List.of("Remera", "Short"),
                1, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).isEmpty();
        assertThat(result.minimoBudgetNecesario()).isNotNull();
        assertThat(result.minimoBudgetNecesario()).isEqualTo(8_000 + 5_000);
    }

    @Test
    void calcularMinimoBudget_nullWhenPoolEmpty() {
        Product remera  = product("Remera Hombre", 8_000, "Remera", "hombre", "Nike", 20);
        Product shortMujer = product("Short Mujer", 5_000, "Short", "mujer", "Nike", 20);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(remera, shortMujer),
                List.of("Remera", "Short"),
                1, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).isEmpty();
        assertThat(result.minimoBudgetNecesario()).isNull();
    }

    @Test
    void greedyMode_picksHighestScoredPerCategoryWithinBudget() {
        Allure.parameter("presupuesto", 20_000);
        Allure.parameter("greedy", true);
        Product r1 = product("Remera Best", 12_000, "Remera", "hombre", "Nike", 5);
        Product s1 = product("Short Exp",    9_000, "Short",  "hombre", "Nike", 10);
        Product s2 = product("Short Cheap",  7_000, "Short",  "hombre", "Puma", 25);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(r1, s1, s2), List.of("Remera", "Short"),
                20_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), true);

        assertThat(result.totalEstimado()).isLessThanOrEqualTo(20_000);
        assertThat(result.slots()).hasSize(2);
        Optional<OutfitService.SlotPick> short_ = result.slots().stream()
                .filter(s -> "Short".equals(s.categoria())).findFirst();
        assertThat(short_).isPresent();
        assertThat(short_.get().nombre()).isEqualTo("Short Cheap");
    }

    @Test
    void greedyMode_respectsHardBudget() {
        Allure.parameter("presupuesto", 12_000);
        Allure.parameter("greedy", true);
        Product r1 = product("Remera A", 15_000, "Remera", "hombre", "Nike", 5);
        Product r2 = product("Remera B", 20_000, "Remera", "hombre", "Puma", 3);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(r1, r2), List.of("Remera"),
                12_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), true);

        assertThat(result.slots()).isEmpty();
        assertThat(result.totalEstimado()).isLessThanOrEqualTo(12_000);
    }

    @Test
    void greedyMode_excluirUrlsHonored() {
        Allure.parameter("greedy", true);
        Product r1 = product("Remera Best", 10_000, "Remera", "hombre", "Nike", 5);
        Product r2 = product("Remera Alt",  10_000, "Remera", "hombre", "Puma", 30);

        String excludedUrl = r1.url();
        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(r1, r2), List.of("Remera"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(excludedUrl), true);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.slots().get(0).url()).isNotEqualTo(excludedUrl);
        assertThat(result.slots().get(0).nombre()).isEqualTo("Remera Alt");
    }

    @Test
    void minimoBudgetNecesario_populatedOnNoFit() {
        Allure.parameter("presupuesto", 1);
        Product remera = product("Remera A", 10_000, "Remera", "hombre", "Nike", 20);
        Product short_ = product("Short A",  8_000,  "Short",  "hombre", "Nike", 20);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(remera, short_), List.of("Remera", "Short"),
                1, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).isEmpty();
        assertThat(result.minimoBudgetNecesario()).isNotNull();
        assertThat(result.minimoBudgetNecesario()).isEqualTo(18_000.0);
    }

    @Test
    void minimoBudgetNecesario_nullOnCatalogGap() {
        Product remera     = product("Remera A",  10_000, "Remera", "hombre", "Nike", 20);
        Product shortMujer = product("Short Mujer", 8_000, "Short", "mujer",  "Nike", 20);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(remera, shortMujer), List.of("Remera", "Short"),
                1, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).isEmpty();
        assertThat(result.minimoBudgetNecesario()).isNull();
    }

    @Test
    void minimoBudgetNecesario_nullOnSuccess() {
        Product remera = product("Remera A", 10_000, "Remera", "hombre", "Nike", 20);

        OutfitService.OutfitBuilderResult result = service.armarPorCategorias(
                List.of(remera), List.of("Remera"),
                50_000, "hombre",
                OutfitService.FeedbackModel.empty(), Set.of(), false);

        assertThat(result.slots()).hasSize(1);
        assertThat(result.minimoBudgetNecesario()).isNull();
    }
}

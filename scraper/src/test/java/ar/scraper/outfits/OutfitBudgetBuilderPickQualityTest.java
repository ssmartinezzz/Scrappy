package ar.scraper.outfits;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Outfit Building")
@Story("Pick quality")
@DisplayName("OutfitBudgetBuilder — pick quality")
class OutfitBudgetBuilderPickQualityTest {

    private final RecommendationService recService = new RecommendationService();
    private final OutfitService service = new OutfitService(recService);

    private Product producto(String nombre, double precio, String categoria,
                             String marca, int scoreP) {
        Product.MlScore ml = new Product.MlScore(scoreP, "", false, "estable", 50);
        return Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria(categoria)
                .genero("hombre")
                .talles(List.of())
                .ml(ml)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(true)
                .build();
    }

    private OutfitService.FeedbackModel sinFeedback() {
        return new OutfitService.FeedbackModel(Set.of(), Map.of(), Set.of());
    }

    private String urlElegida(OutfitService.OutfitBuilderResult r, String slot) {
        return r.slots().stream()
                .filter(s -> s.slot().equals(slot))
                .map(OutfitService.SlotPick::url)
                .findFirst().orElse(null);
    }

    @Test
    @DisplayName("a generous budget does not collapse to the cheapest product in the pool")
    void presupuestoAmplioNoTerminaEnLoMasBarato() {
        Product barato = producto("Remera Barata", 10_000, "Remera", "MarcaA", 10);
        Product caro   = producto("Remera Buena",  95_000, "Remera", "MarcaB", 60);

        OutfitService.OutfitBuilderResult r = service.armarPorCategorias(
                List.of(barato, caro), List.of("Remera"), 100_000, "hombre", sinFeedback());

        assertThat(urlElegida(r, OutfitService.SUBSLOT_TORSO_BASE))
                .as("with $100.000 to spend the builder should not pick the $10.000 item")
                .isEqualTo(caro.url());
    }

    @Test
    @DisplayName("likes tilt the pick, not just dislikes")
    void losLikesInclinanLaEleccion() {
        Product gustada = producto("Remera Gustada", 50_000, "Remera", "Querida", 40);
        Product neutra  = producto("Remera Neutra",  50_000, "Remera", "Ignota",  40);

        OutfitService.FeedbackModel feedback = new OutfitService.FeedbackModel(
                Set.of(),
                Map.of(OutfitService.FeedbackModel.keyOf(gustada), 3),
                Set.of());

        for (int i = 0; i < 50; i++) {
            OutfitService.OutfitBuilderResult r = service.armarPorCategorias(
                    List.of(gustada, neutra), List.of("Remera"), 50_000, "hombre", feedback);

            assertThat(urlElegida(r, OutfitService.SUBSLOT_TORSO_BASE))
                    .as("a liked marca|categoria pair should win against an equal-scoring stranger")
                    .isEqualTo(gustada.url());
        }
    }

    @Test
    @DisplayName("a slightly worse candidate wins when it avoids repeating a brand")
    void evitaRepetirMarcaEntreSlots() {
        Product torso        = producto("Remera Uno",  50_000, "Remera",  "Uno", 20);
        Product piernasMisma = producto("Jogging Uno", 50_000, "Jogging", "Uno", 20);
        Product piernasOtra  = producto("Jogging Dos", 50_000, "Jogging", "Dos", 30);

        OutfitService.OutfitBuilderResult r = service.armarPorCategorias(
                List.of(torso, piernasMisma, piernasOtra),
                List.of("Remera", "Jogging"), 100_000, "hombre", sinFeedback());

        assertThat(urlElegida(r, OutfitService.SLOT_PIERNAS))
                .as("repeating the torso brand should cost more than the small ML gap")
                .isEqualTo(piernasOtra.url());
    }
}

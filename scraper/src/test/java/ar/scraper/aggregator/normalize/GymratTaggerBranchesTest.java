package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Gymrat tagging")
@DisplayName("GymratTagger — hard guards and the entreno site")
class GymratTaggerBranchesTest {

    private final GymratTagger tagger = new GymratTagger();

    @Test
    void supplementsAndFoodAreNeverGymratClothing() {
        assertThat(tagger.esGymrat("Remera Nike Training", "bulks", "Suplemento", "", "nike")).isFalse();
        assertThat(tagger.esGymrat("Barra Proteica Nike", "entreno", "Alimentos", "", "nike")).isFalse();
    }

    @Test
    void aShirtOrPoloIsStreetWearEvenFromAGymBrand() {
        assertThat(tagger.esGymrat("Camisa Nike Oxford", "bulks", "Camisa", "", "nike")).isFalse();
        assertThat(tagger.esGymrat("Chomba Puma Golf", "entreno", "Chomba", "", "puma")).isFalse();
        assertThat(tagger.esGymrat("Remera Nike Dry Fit", "otro-sitio", "Remera", "", "nike")).isTrue();
    }

    @Test
    void everyClothingProductOfTheEntrenoSiteIsGymrat() {
        assertThat(tagger.esGymrat("Remera Lisa Algodón", "entreno", "Remera", "", "")).isTrue();
        assertThat(tagger.esGymrat("Remera Lisa Algodón", "otro-sitio", "Remera", "", "")).isFalse();
    }
}

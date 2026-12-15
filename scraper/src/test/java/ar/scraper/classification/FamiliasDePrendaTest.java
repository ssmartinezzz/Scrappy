package ar.scraper.classification;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Classification")
@Feature("Garment families")
@DisplayName("FamiliasDePrenda — a refinement may move a row inside its family, never across")
class FamiliasDePrendaTest {

    @Test
    @DisplayName("a shoe is never a Calza, a Remera never a Short, but a Remera may be a Musculosa")
    void crossingFamiliesIsDetected() {
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Zapatilla", "Calza")).isTrue();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Remera", "Short")).isTrue();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Zapatilla", "Zapatilla Running")).isFalse();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Remera", "Musculosa")).isFalse();
    }

    @Test
    @DisplayName("a category outside the garment families is never blocked, in either direction")
    void otherCategoriesAreFree() {
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Otros", "Calza")).isFalse();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Calza", "Pelota")).isFalse();
        assertThat(FamiliasDePrenda.cruzaDeFamilia(null, "Calza")).isFalse();
        assertThat(FamiliasDePrenda.esPrenda("Pelota")).isFalse();
        assertThat(FamiliasDePrenda.esPrenda("Jogging")).isTrue();
    }

    @Test
    @DisplayName("the text model knows neither Corbata nor Body, so it cannot move them to another garment")
    void tiesAndBodiesStandAlone() {
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Corbata", "Bufanda")).isTrue();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Body", "Remera")).isTrue();
        assertThat(FamiliasDePrenda.cruzaDeFamilia("Body", "Enterito")).isTrue();
    }
}

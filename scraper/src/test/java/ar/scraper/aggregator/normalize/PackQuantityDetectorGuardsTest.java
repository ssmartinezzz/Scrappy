package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Pack quantity")
@DisplayName("PackQuantityDetector — guards, limits and the top-plus-bottom combo")
class PackQuantityDetectorGuardsTest {

    private final PackQuantityDetector pack = new PackQuantityDetector();

    private int n(String nombre) {
        return pack.detectar(nombre, "");
    }

    @Test
    void aBlankNameIsASingleUnit() {
        assertThat(pack.detectar(null, "")).isEqualTo(1);
        assertThat(pack.detectar("", "")).isEqualTo(1);
        assertThat(pack.detectar("   ", "")).isEqualTo(1);
    }

    @Test
    void aNonTextileProductNeverCountsAPack() {
        assertThat(n("Crema Hidratante Corporal Pack x3 200 ml")).isEqualTo(1);
        assertThat(n("Shampoo Anticaspa Pack x2 400 ml")).isEqualTo(1);
    }

    @Test
    void aSizeRangeOrAColourCountIsNotAQuantity() {
        assertThat(n("Remeras Lisas Pack x3 Talle 38 al 46")).isEqualTo(1);
        assertThat(n("Remeras Lisas Pack x3 Talles 38-46")).isEqualTo(1);
        assertThat(n("Medias Pack x3 en 4 colores")).isEqualTo(1);
        assertThat(n("Medias Pack x3 Negras")).isEqualTo(3);
    }

    @Test
    void onlyCountsBetweenTwoAndTwelveAreKept() {
        assertThat(n("Medias Pack x1 Negras")).isEqualTo(1);
        assertThat(n("Medias Pack x2 Negras")).isEqualTo(2);
        assertThat(n("Medias Pack x12 Negras")).isEqualTo(12);
        assertThat(n("Medias Pack x13 Negras")).isEqualTo(1);
    }

    @Test
    void aTopAndABottomJoinedByAConnectorAreACombo() {
        assertThat(n("Remera + Short Deportivo Hombre")).isEqualTo(2);
        assertThat(n("Short y Remera Running Hombre")).isEqualTo(2);
        assertThat(n("Conjunto Buzo / Jogging Hombre")).isEqualTo(2);
        assertThat(n("Buzo Canguro Jogger Hombre")).isEqualTo(1);
        assertThat(n("Remera Short Deportivo Hombre")).isEqualTo(1);
    }

    @Test
    void theConnectorMustSitWithinThirtyCharactersOfBothGarments() {
        assertThat(n("remera" + "+" + " ".repeat(29) + "short")).isEqualTo(2);
        assertThat(n("remera" + "+" + " ".repeat(30) + "short")).isEqualTo(1);
        assertThat(n("Remera De Algodón Peinado Super Suave + Short")).isEqualTo(1);
    }

    @Test
    void theEarliestGarmentWordOfEachGroupSetsTheGap() {
        // "camisaco" and "camisa" start at the same place: the shorter one must win, so the gap is 31 characters
        assertThat(n("camisaco" + "+" + " ".repeat(28) + "short")).isEqualTo(1);
        assertThat(n("camisaco" + "+" + " ".repeat(27) + "short")).isEqualTo(2);
        assertThat(n("jean + remera")).isEqualTo(2);
    }
}

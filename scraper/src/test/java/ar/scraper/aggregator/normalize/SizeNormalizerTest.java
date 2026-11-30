package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sizes")
@DisplayName("SizeNormalizer — store size labels into the canonical ones")
class SizeNormalizerTest {

    private final SizeNormalizer sizes = new SizeNormalizer();

    @Test
    void wordSizesMapToTheirCanonicalLetters() {
        assertThat(sizes.normalizar(List.of("Small", " Medium ", "grande", "Extra Large", "3XL", "Talle Unico")))
                .containsExactly("S", "M", "L", "XL", "XXXL", "Único");
    }

    @Test
    void numericAndLetterSizesAreUpperCasedAndStripped() {
        assertThat(sizes.normalizar(List.of("m", "xl", "42", "42.5", "38/39", "T-40")))
                .containsExactly("M", "XL", "42", "42.5", "38/39", "T40");
    }

    @Test
    void aStoreWithOnlyTheDefaultVariantHasNoSizes() {
        assertThat(sizes.normalizar(List.of("Default Title"))).isEmpty();
        assertThat(sizes.normalizar(Arrays.asList(null, "", "   ", "Default Title", "S"))).containsExactly("S");
    }

    @Test
    void duplicatesAfterNormalisationCollapse() {
        assertThat(sizes.normalizar(List.of("m", "M", "medium", "Mediano"))).containsExactly("M");
    }

    @Test
    void aMissingListIsAnEmptyListAndLongLabelsAreDropped() {
        assertThat(sizes.normalizar(null)).isEmpty();
        assertThat(sizes.normalizar(List.of("XXXXXL", "XXXXXXL", "Talle Especial Grande"))).containsExactly("XXXXXL");
    }
}

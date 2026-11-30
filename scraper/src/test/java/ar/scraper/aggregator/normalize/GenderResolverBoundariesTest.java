package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Gender")
@DisplayName("GenderResolver — signals the other tests leave to the site tag")
class GenderResolverBoundariesTest {

    private final GenderResolver gender = new GenderResolver();

    @Test
    void anExplicitWomenPhraseInTheNameBeatsTheSiteTag() {
        assertThat(gender.resolver("hombre", "Remera de mujer algodón", "Remera")).isEqualTo("mujer");
        assertThat(gender.resolver("hombre", "Buzo para mujer canguro", "Buzo")).isEqualTo("mujer");
    }

    @Test
    void aWomenTokenInTheSiteTagCountsEvenWhenTheNameIsSilent() {
        assertThat(gender.resolver("Girl", "Remera Básica Lisa", "Remera")).isEqualTo("mujer");
        assertThat(gender.resolver("Wmn", "Remera Básica Lisa", "Remera")).isEqualTo("mujer");
    }

    @Test
    void whenNothingElseSpeaksTheSiteTagIsKeptLowerCased() {
        assertThat(gender.resolver(" Deportivo ", "Remera Básica Lisa", "Remera")).isEqualTo("deportivo");
        assertThat(gender.resolver("", "Remera Básica Lisa", "Remera")).isEmpty();
    }

    @Test
    void womenWordsAreRecognisedWhateverLettersTheyUse() {
        assertThat(gender.resolver("", "Calza Térmica Gym", "Remera")).isEqualTo("mujer");
        assertThat(gender.resolver("", "Damas Zapatillas Zumba", "Zapatilla")).isEqualTo("mujer");
        assertThat(gender.resolver("", "Wmn Zip Top", "Remera")).isEqualTo("mujer");
    }

    @Test
    void aWordGluedToADigitIsAnotherWord() {
        assertThat(gender.resolver("", "Remera Wmn0 Lisa", "Remera")).isEmpty();
        assertThat(gender.resolver("", "Remera Wmn9 Lisa", "Remera")).isEmpty();
        assertThat(gender.resolver("", "Remera Wmna Lisa", "Remera")).isEmpty();
        assertThat(gender.resolver("", "Remera Wmnz Lisa", "Remera")).isEmpty();
    }
}

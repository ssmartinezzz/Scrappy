package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Subcategories")
@DisplayName("LeadingNounRules — rows of leader, required words and vetoes")
class LeadingNounRulesTest {

    private static final String VOCABULARIO =
        "Mate|Termo| termo , termos |;"
        + "Mate|Mate Imperial| mate | imperial , torpedo | yerbero;"
        + "Mate|Mate| mate |;"
        + "Otro|Taza| taza |";

    private final LeadingNounRules sinPrefijo = new LeadingNounRules(VOCABULARIO, Map.of("Bazar", "Mate", "Varios", "Otro"), "");

    @Test
    void theFirstRowOfTheCategoryThatFiresWins() {
        assertThat(sinPrefijo.handles("Bazar")).isTrue();
        assertThat(sinPrefijo.handles("Remeras")).isFalse();
        assertThat(sinPrefijo.resolver("Bazar", "Termo Stanley Clásico 1 Litro")).isEqualTo("Termo");
        assertThat(sinPrefijo.resolver("Bazar", "Termos Lumilagro Acero")).isEqualTo("Termo");
        assertThat(sinPrefijo.resolver("Bazar", "Mate Torpedo Cuero Premium")).isEqualTo("Mate Imperial");
        assertThat(sinPrefijo.resolver("Bazar", "Mate Camionero Algarrobo")).isEqualTo("Mate");
    }

    @Test
    void aRowOnlyAppliesToItsOwnCategory() {
        assertThat(sinPrefijo.resolver("Varios", "Taza De Cerámica Blanca")).isEqualTo("Taza");
        assertThat(sinPrefijo.resolver("Varios", "Termo Stanley Clásico")).isEmpty();
        assertThat(sinPrefijo.resolver("Bazar", "Taza De Cerámica Blanca")).isEmpty();
    }

    @Test
    void theRequiredWordsAndTheVetoesAreBothChecked() {
        assertThat(sinPrefijo.resolver("Bazar", "Mate Imperial Cuero Cosido")).isEqualTo("Mate Imperial");
        assertThat(sinPrefijo.resolver("Bazar", "Mate Cuero Cosido")).isEqualTo("Mate");
        assertThat(sinPrefijo.resolver("Bazar", "Mate Imperial Yerbero Set")).isEqualTo("Mate");
    }

    @Test
    void theLeaderMustOpenTheNameAfterTheSalePrefix() {
        assertThat(sinPrefijo.resolver("Bazar", "Pack x2 Termo Stanley")).isEqualTo("Termo");
        assertThat(sinPrefijo.resolver("Bazar", "Combo Kit 3 Termo Stanley")).isEqualTo("Termo");
        assertThat(sinPrefijo.resolver("Bazar", "Funda Para Termo Stanley")).isEmpty();
        assertThat(sinPrefijo.resolver("Bazar", "Termo+Mate Set Regalo")).isEqualTo("Termo");
    }

    @Test
    void aVocabularyAddsItsOwnSalePrefixWords() {
        LeadingNounRules conPrefijo = new LeadingNounRules(VOCABULARIO, Map.of("Bazar", "Mate"), "oferta|lanzamiento");

        assertThat(conPrefijo.resolver("Bazar", "Oferta Termo Stanley Clásico")).isEqualTo("Termo");
        assertThat(conPrefijo.resolver("Bazar", "Lanzamiento Oferta Termo Stanley")).isEqualTo("Termo");
        assertThat(sinPrefijo.resolver("Bazar", "Oferta Termo Stanley Clásico")).isEmpty();
    }
}

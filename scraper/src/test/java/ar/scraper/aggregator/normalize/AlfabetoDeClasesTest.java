package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Normalization")
@Feature("Keyword matching")
@DisplayName("AlfabetoDeClases — character classes of the keyword alphabet")
class AlfabetoDeClasesTest {

    private static String[][] chars(int from, int toInclusive) {
        StringBuilder sb = new StringBuilder();
        for (int c = from; c <= toInclusive; c++) sb.append((char) c);
        return new String[][] {{sb.toString()}};
    }

    @Test
    void classesFollowCharacterOrderAndUnknownCharactersAreClassZero() {
        AlfabetoDeClases a = new AlfabetoDeClases(new String[][] {{"cab"}, {"ñu", "b"}});

        assertThat(a.clase('a')).isEqualTo(1);
        assertThat(a.clase('b')).isEqualTo(2);
        assertThat(a.clase('c')).isEqualTo(3);
        assertThat(a.clase('u')).isEqualTo(4);
        assertThat(a.clase('ñ')).isEqualTo(5);
        assertThat(a.clase('z')).isZero();
        assertThat(a.clase('é')).isZero();
        assertThat(a.clase('€')).isZero();
        assertThat(a.cantidad()).isEqualTo(6);
    }

    @Test
    void anEmptyAlphabetStillHasTheUnknownClass() {
        AlfabetoDeClases a = new AlfabetoDeClases(new String[][] {});

        assertThat(a.cantidad()).isEqualTo(1);
        assertThat(a.clase('a')).isZero();
        assertThat(a.clase('ñ')).isZero();
    }

    @Test
    void theLastCharacterOfEveryWordCounts() {
        AlfabetoDeClases a = new AlfabetoDeClases(new String[][] {{"ab"}, {"xyz"}});

        assertThat(a.clase('b')).isEqualTo(2);
        assertThat(a.clase('z')).isEqualTo(5);
        assertThat(a.cantidad()).isEqualTo(6);
    }

    @Test
    void theAsciiLimitSplitsBetweenTheTableAndTheSortedExtras() {
        AlfabetoDeClases a = new AlfabetoDeClases(new String[][] {{"\u007f\u0080\u0081"}});

        assertThat(a.clase('\u007f')).isEqualTo(1);
        assertThat(a.clase('\u0080')).isEqualTo(2);
        assertThat(a.clase('\u0081')).isEqualTo(3);
        assertThat(a.clase('~')).isZero();
        assertThat(a.clase('\u0082')).isZero();
        assertThat(a.clase('\u0000')).isZero();
    }

    @Test
    void theSmallestExtraCharacterIsNotMistakenForUnknown() {
        AlfabetoDeClases a = new AlfabetoDeClases(new String[][] {{"ñ", "á"}});

        assertThat(a.clase('á')).isEqualTo(1);
        assertThat(a.clase('ñ')).isEqualTo(2);
    }

    @Test
    void classesAboveOneHundredTwentySevenSurviveTheByteStorage() {
        AlfabetoDeClases a = new AlfabetoDeClases(chars(1, 255));

        for (int c = 1; c <= 255; c++) assertThat(a.clase((char) c)).as("char %d", c).isEqualTo(c);
        assertThat(a.clase('\u0000')).isZero();
        assertThat(a.clase('Ā')).isZero();
        assertThat(a.cantidad()).isEqualTo(256);
    }

    @Test
    void anAlphabetOfTwoHundredFiftySixCharactersIsRejected() {
        assertThatThrownBy(() -> new AlfabetoDeClases(chars(0, 255)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256");
        assertThat(new AlfabetoDeClases(chars(0, 254)).cantidad()).isEqualTo(256);
    }
}

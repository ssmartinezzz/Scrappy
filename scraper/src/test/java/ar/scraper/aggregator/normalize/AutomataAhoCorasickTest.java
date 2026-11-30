package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The production automaton is built once, in a static initialiser, so only a freshly built small one
 * can pin its construction. Results are read as "which keyword groups matched".
 */
@Epic("Normalization")
@Feature("Keyword matching")
@DisplayName("AutomataAhoCorasick — which keyword groups a text contains or starts with")
class AutomataAhoCorasickTest {

    private static List<Integer> ids(long[] marcados, int grupos) {
        List<Integer> out = new ArrayList<>();
        for (int id = 0; id < grupos; id++) if (IndiceDePalabrasClave.marcado(marcados, id)) out.add(id);
        return out;
    }

    private static List<Integer> contenidos(AutomataAhoCorasick a, String texto, int grupos) {
        return ids(a.contenidos(texto), grupos);
    }

    private static List<Integer> prefijos(AutomataAhoCorasick a, String texto, int grupos) {
        return ids(a.prefijos(texto), grupos);
    }

    private static final String[][] CLASICO = {{"he"}, {"she"}, {"his"}, {"hers"}, {"s"}};

    @Test
    void everyOccurrenceIsFoundIncludingThoseReachedThroughFailureLinks() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(CLASICO);

        assertThat(contenidos(a, "ushers", 5)).containsExactly(0, 1, 3, 4);
        assertThat(contenidos(a, "his", 5)).containsExactly(2, 4);
        assertThat(contenidos(a, "ahishers", 5)).containsExactly(0, 1, 2, 3, 4);
        assertThat(contenidos(a, "hhe", 5)).containsExactly(0);
        assertThat(contenidos(a, "sh", 5)).containsExactly(4);
        assertThat(contenidos(a, "xyz", 5)).isEmpty();
        assertThat(contenidos(a, "", 5)).isEmpty();
    }

    @Test
    void aKeywordNestedInsideALongerOneIsReportedWithIt() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"gorro de lana"}, {"gorro"}, {"lana"}, {"ro d"}});

        assertThat(contenidos(a, " gorro de lana ", 4)).containsExactly(0, 1, 2, 3);
        assertThat(contenidos(a, " gorro de seda ", 4)).containsExactly(1, 3);
    }

    @Test
    void aFailureLinkResumesInTheMiddleOfAnotherKeyword() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"abcd"}, {"bce"}});

        assertThat(contenidos(a, "abce", 2)).containsExactly(1);
        assertThat(contenidos(a, "ababcd", 2)).containsExactly(0);
        assertThat(contenidos(a, "abcbce", 2)).containsExactly(1);
        assertThat(contenidos(a, "abcd bce", 2)).containsExactly(0, 1);
    }

    @Test
    void severalWordsOfOneGroupAllMapToThatGroup() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"gorro", "gorra", "boina"}, {"bufanda"}});

        assertThat(contenidos(a, " una gorra ", 2)).containsExactly(0);
        assertThat(contenidos(a, " una boina y una bufanda ", 2)).containsExactly(0, 1);
        assertThat(contenidos(a, " bufanda gorro ", 2)).containsExactly(0, 1);
        assertThat(contenidos(a, " gorr ", 2)).isEmpty();
    }

    @Test
    void sharedWordsBelongToEveryGroupThatListsThem() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"short", "bermuda"}, {"short"}, {"bermuda", "pollera"}});

        assertThat(contenidos(a, " short ", 3)).containsExactly(0, 1);
        assertThat(contenidos(a, " bermuda ", 3)).containsExactly(0, 2);
        assertThat(contenidos(a, " pollera short ", 3)).containsExactly(0, 1, 2);
    }

    @Test
    void theEmptyKeywordMatchesEverythingEvenAnEmptyText() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"", "zz"}, {"ab"}});

        assertThat(contenidos(a, "", 2)).containsExactly(0);
        assertThat(contenidos(a, "xyz", 2)).containsExactly(0);
        assertThat(contenidos(a, "xabz", 2)).containsExactly(0, 1);
        assertThat(prefijos(a, "", 2)).containsExactly(0);
        assertThat(prefijos(a, "xyz", 2)).containsExactly(0);
    }

    @Test
    void prefixesAreOnlyTheKeywordsTheTextStartsWith() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"ab"}, {"abc"}, {"b"}, {"abd", "xy"}});

        assertThat(prefijos(a, "abcdef", 4)).containsExactly(0, 1);
        assertThat(prefijos(a, "ab", 4)).containsExactly(0);
        assertThat(prefijos(a, "a", 4)).isEmpty();
        assertThat(prefijos(a, "xab", 4)).isEmpty();
        assertThat(prefijos(a, "bab", 4)).containsExactly(2);
        assertThat(prefijos(a, "abdxy", 4)).containsExactly(0, 3);
        assertThat(prefijos(a, "xyab", 4)).containsExactly(3);
        assertThat(prefijos(a, "zab", 4)).isEmpty();
    }

    @Test
    void aMissedPrefixDoesNotResumeFromAFailureLink() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"ab"}, {"b"}});

        assertThat(prefijos(a, "xb", 2)).isEmpty();
        assertThat(contenidos(a, "xb", 2)).containsExactly(1);
        assertThat(prefijos(a, "aab", 2)).isEmpty();
        assertThat(contenidos(a, "aab", 2)).containsExactly(0, 1);
    }

    @Test
    void charactersOutsideTheAlphabetResetTheMatch() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{"campera"}, {"niño"}});

        assertThat(contenidos(a, "camp era", 2)).isEmpty();
        assertThat(contenidos(a, "campéra", 2)).isEmpty();
        assertThat(contenidos(a, "un niño", 2)).containsExactly(1);
        assertThat(contenidos(a, "un nino", 2)).isEmpty();
        assertThat(contenidos(a, "campera niñoé", 2)).containsExactly(0, 1);
    }

    @Test
    void groupsBeyondTheFirstLongWordKeepTheirOwnBit() {
        int grupos = 130;
        String[][] palabras = new String[grupos][];
        for (int g = 0; g < grupos; g++) palabras[g] = new String[] {"k" + Integer.toString(g, 36) + "z"};
        AutomataAhoCorasick a = new AutomataAhoCorasick(palabras);

        assertThat(a.contenidos("")).hasSize(3);
        for (int g : new int[] {0, 1, 63, 64, 65, 100, 127, 128, 129}) {
            assertThat(contenidos(a, " " + palabras[g][0] + " ", grupos)).as("group %d", g).containsExactly(g);
            assertThat(prefijos(a, palabras[g][0] + " ", grupos)).as("prefix of group %d", g).containsExactly(g);
        }
        assertThat(contenidos(a, " " + palabras[3][0] + palabras[70][0] + palabras[129][0], grupos))
                .containsExactly(3, 70, 129);
    }

    @Test
    void theSetWidthGrowsOnlyWhenTheGroupCountPassesAMultipleOfSixtyFour() {
        assertThat(new AutomataAhoCorasick(groups(1)).contenidos("")).hasSize(1);
        assertThat(new AutomataAhoCorasick(groups(64)).contenidos("")).hasSize(1);
        assertThat(new AutomataAhoCorasick(groups(65)).contenidos("")).hasSize(2);
        assertThat(new AutomataAhoCorasick(groups(128)).contenidos("")).hasSize(2);
        assertThat(new AutomataAhoCorasick(groups(129)).contenidos("")).hasSize(3);
        assertThat(new AutomataAhoCorasick(groups(129)).prefijos("")).hasSize(3);
    }

    @Test
    void groupsOfSixtyFourStillAnswerForTheLastOne() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(groups(64));

        assertThat(contenidos(a, "w063 w000", 64)).containsExactly(0, 63);
    }

    private static String[][] groups(int n) {
        String[][] g = new String[n][];
        for (int i = 0; i < n; i++) g[i] = new String[] {String.format("w%03d", i)};
        return g;
    }

    @Test
    void anAutomatonWithNoKeywordsMatchesNothing() {
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {});

        assertThat(a.contenidos("cualquier texto")).hasSize(0);
        assertThat(a.prefijos("cualquier texto")).hasSize(0);
    }

    @Test
    void aKeywordMadeOfEveryAlphabetClassStillMatches() {
        String palabra = "abcdefghijklmnopqrstuvwxyz0123456789 -ñáéíóúü";
        AutomataAhoCorasick a = new AutomataAhoCorasick(new String[][] {{palabra}, {"ñ"}, {"9 -ñ"}});

        assertThat(contenidos(a, " " + palabra + " ", 3)).containsExactly(0, 1, 2);
        assertThat(prefijos(a, palabra, 3)).containsExactly(0);
    }

    @Test
    void theStateTableLimitIsSixtyFiveThousandFiveHundredThirtyFiveStates() {
        String cabe = "a".repeat(65_534);
        String enElBorde = "a".repeat(65_535);
        String sobra = "a".repeat(65_536);

        assertThat(contenidos(new AutomataAhoCorasick(new String[][] {{cabe}}), cabe, 1)).containsExactly(0);
        assertThat(contenidos(new AutomataAhoCorasick(new String[][] {{enElBorde}}), enElBorde, 1)).containsExactly(0);
        assertThatThrownBy(() -> new AutomataAhoCorasick(new String[][] {{sobra}}))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("too many states");
    }
}

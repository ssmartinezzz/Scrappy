package ar.scraper.catalog;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TalleOrderTest {

    private static Map<String, Long> of(String... keys) {
        Map<String, Long> m = new LinkedHashMap<>();
        long n = 1;
        for (String k : keys) m.put(k, n++);
        return m;
    }

    @Test
    void lettersFollowTheSizeLadderNotAlphabeticalOrder() {
        assertThat(TalleOrder.sortTalles(of("XL", "S", "XS", "3XL", "M", "L", "XXL", "4XL", "XXXL")).keySet())
                .containsExactly("XS", "S", "M", "L", "XL", "XXL", "XXXL", "3XL", "4XL");
    }

    @Test
    void lettersMatchCaseInsensitivelyAndKeepTheirSpelling() {
        assertThat(TalleOrder.sortTalles(of("l", "xs")).keySet()).containsExactly("xs", "l");
    }

    @Test
    void numbersSortNumericallyAfterLettersAndTheRestLast() {
        Map<String, Long> out = TalleOrder.sortTalles(of("Zeta", "42", "alfa", "38.5", "M", "100", "9"));
        assertThat(out.keySet()).containsExactly("M", "9", "38.5", "42", "100", "alfa", "Zeta");
    }

    @Test
    void countsTravelWithTheirKey() {
        Map<String, Long> in = of("L", "S");
        assertThat(TalleOrder.sortTalles(in)).containsExactly(Map.entry("S", 2L), Map.entry("L", 1L));
    }

    @Test
    void emptyStaysEmpty() {
        assertThat(TalleOrder.sortTalles(Map.of())).isEmpty();
    }
}

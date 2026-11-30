package ar.scraper.model.promo;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PromosDeCorridaTest {

    @Test
    void emptyOnlyWhenNothingWasReadAndNothingFound() {
        assertThat(PromosDeCorrida.VACIO.esVacio()).isTrue();
        assertThat(new PromosDeCorrida(Map.of(), Set.of("s")).esVacio()).isFalse();
        assertThat(new PromosDeCorrida(Map.of("s", List.of()), Set.of()).esVacio()).isFalse();
        assertThat(new PromosDeCorrida(Map.of("s", List.of()), Set.of("s")).esVacio()).isFalse();
    }
}

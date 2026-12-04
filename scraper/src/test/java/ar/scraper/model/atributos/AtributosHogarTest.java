package ar.scraper.model.atributos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Colchon, Pintura and Iluminacion records — abstention is zero, never negative")
class AtributosHogarTest {

    @Test
    @DisplayName("a negative measure collapses to the abstention value in every record")
    void normaliza() {
        assertThat(new AtributosColchon(-1, -2, -3)).isEqualTo(new AtributosColchon(0, 0, 0));
        assertThat(new AtributosPintura(-1.0).litros()).isZero();
        assertThat(new AtributosIluminacion(-1.0).watts()).isZero();
    }
}

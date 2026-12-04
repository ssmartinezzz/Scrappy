package ar.scraper.model.atributos;

import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosSuplemento — abstention is one canonical shape")
class AtributosSuplementoTest {

    @Test
    @DisplayName("a null subtipo becomes empty and a non-positive size has no family")
    void normaliza() {
        AtributosSuplemento a = new AtributosSuplemento(null, FamiliaDeTamanio.MASA, 0.0);
        assertThat(a.subtipo()).isEmpty();
        assertThat(a.conSubtipo()).isFalse();
        assertThat(a.tamanioFamilia()).isEqualTo(FamiliaDeTamanio.DESCONOCIDA);
        assertThat(a).isEqualTo(AtributosSuplemento.SIN_DATOS);
    }

    @Test
    @DisplayName("a family without a value, and a value without a family, both collapse")
    void parCoherente() {
        assertThat(new AtributosSuplemento("Zinc", null, 50.0).tamanioValor()).isZero();
        assertThat(new AtributosSuplemento("Zinc", FamiliaDeTamanio.CONTEO, 60.0).conSubtipo()).isTrue();
    }
}

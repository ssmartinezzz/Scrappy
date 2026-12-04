package ar.scraper.model.atributos;

import ar.scraper.model.atributos.belleza.Concentracion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosPerfume and AtributosDesodorante — abstention is one canonical shape")
class AtributosBellezaTest {

    @Test
    @DisplayName("a negative volume and a null concentration collapse to the abstention values")
    void normaliza() {
        assertThat(new AtributosPerfume(-5, null)).isEqualTo(new AtributosPerfume(0, Concentracion.DESCONOCIDA));
        assertThat(new AtributosDesodorante(-1).volumenMl()).isZero();
    }

    @Test
    @DisplayName("etiqueta and deEtiqueta are inverse for every known concentration")
    void etiquetas() {
        for (Concentracion c : Concentracion.values()) {
            if (c.conocida()) assertThat(Concentracion.deEtiqueta(c.etiqueta())).isEqualTo(c);
        }
        assertThat(Concentracion.deEtiqueta("")).isEqualTo(Concentracion.DESCONOCIDA);
        assertThat(Concentracion.deEtiqueta("Inventada")).isEqualTo(Concentracion.DESCONOCIDA);
    }
}

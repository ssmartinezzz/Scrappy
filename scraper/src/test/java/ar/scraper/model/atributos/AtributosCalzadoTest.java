package ar.scraper.model.atributos;

import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosCalzado and UsoDeCalzado — the use comes from the categoria and abstention is one shape")
class AtributosCalzadoTest {

    @Test
    @DisplayName("each Zapatilla categoria maps to one use and the plain Zapatilla and unknown ones to none")
    void usoPorCategoria() {
        assertThat(UsoDeCalzado.deCategoria("Zapatilla Running")).isEqualTo(UsoDeCalzado.RUNNING);
        assertThat(UsoDeCalzado.deCategoria("Zapatilla Entrenamiento")).isEqualTo(UsoDeCalzado.ENTRENAMIENTO);
        assertThat(UsoDeCalzado.deCategoria("Zapatilla Skate")).isEqualTo(UsoDeCalzado.SKATE);
        assertThat(UsoDeCalzado.deCategoria("Zapatilla Urbana")).isEqualTo(UsoDeCalzado.URBANA);
        assertThat(UsoDeCalzado.deCategoria("Zapatilla Trekking")).isEqualTo(UsoDeCalzado.TREKKING);
        assertThat(UsoDeCalzado.deCategoria("Sneaker")).isEqualTo(UsoDeCalzado.SNEAKER);
        assertThat(UsoDeCalzado.deCategoria("Zapatilla")).isEqualTo(UsoDeCalzado.DESCONOCIDO);
        assertThat(UsoDeCalzado.deCategoria("Remera")).isEqualTo(UsoDeCalzado.DESCONOCIDO);
        assertThat(UsoDeCalzado.deCategoria(null)).isEqualTo(UsoDeCalzado.DESCONOCIDO);
    }

    @Test
    @DisplayName("etiqueta and deEtiqueta are inverse for every known use")
    void etiquetas() {
        for (UsoDeCalzado u : UsoDeCalzado.values()) {
            if (u.conocido()) assertThat(UsoDeCalzado.deEtiqueta(u.etiqueta())).isEqualTo(u);
        }
        assertThat(UsoDeCalzado.deEtiqueta("")).isEqualTo(UsoDeCalzado.DESCONOCIDO);
        assertThat(UsoDeCalzado.deEtiqueta("Inventado")).isEqualTo(UsoDeCalzado.DESCONOCIDO);
    }

    @Test
    @DisplayName("the categoria set is the six Zapatilla splits plus the plain Zapatilla")
    void categorias() {
        assertThat(AtributosCalzado.CATEGORIAS).containsExactlyInAnyOrder("Zapatilla", "Zapatilla Running",
                "Zapatilla Entrenamiento", "Zapatilla Skate", "Zapatilla Urbana", "Zapatilla Trekking", "Sneaker");
    }

    @Test
    @DisplayName("null fields collapse to the abstention values")
    void normaliza() {
        AtributosCalzado vacio = new AtributosCalzado(null, null);
        assertThat(vacio.uso()).isEqualTo(UsoDeCalzado.DESCONOCIDO);
        assertThat(vacio.modelo()).isEmpty();
        assertThat(vacio.conModelo()).isFalse();
        assertThat(new AtributosCalzado(UsoDeCalzado.RUNNING, "ride").conModelo()).isTrue();
    }
}

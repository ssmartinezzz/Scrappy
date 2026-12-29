package ar.scraper.model.atributos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosJuguete — a missing franchise is one canonical empty value")
class AtributosJugueteTest {

    @Test
    @DisplayName("null collapses to the empty franchise and conFranquicia reflects it")
    void normaliza() {
        assertThat(new AtributosJuguete(null)).isEqualTo(new AtributosJuguete(""));
        assertThat(new AtributosJuguete(null).conFranquicia()).isFalse();
        assertThat(new AtributosJuguete("Marvel").conFranquicia()).isTrue();
    }

    @Test
    @DisplayName("the categoria set is the seven toy categorias")
    void categorias() {
        assertThat(AtributosJuguete.CATEGORIAS).containsExactlyInAnyOrder(
                "Juguete", "LEGO", "Peluche", "Figura Coleccionable", "Juego de Mesa", "Rompecabezas", "TCG");
    }
}

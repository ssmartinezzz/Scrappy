package ar.scraper.outfits;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static ar.scraper.outfits.EscalaDeRasgos.cubetas;
import static ar.scraper.outfits.EscalaDeRasgos.desde;
import static ar.scraper.outfits.EscalaDeRasgos.escalera;
import static ar.scraper.outfits.EscalaDeRasgos.hasta;
import static ar.scraper.outfits.EscalaDeRasgos.tramo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("EscalaDeRasgos: buckets, ladders and abstention")
class EscalaDeRasgosTest {

    private static final EscalaDeRasgos ESCALERA = escalera("tamanio",
            hasta("chico", 10), tramo("medio", 10, 20), desde("grande", 20));
    private static final EscalaDeRasgos CUBETAS = cubetas("tamanio",
            hasta("chico", 10), tramo("medio", 10, 20), desde("grande", 20));

    private static List<String> rasgos(EscalaDeRasgos escala, double valor) {
        List<String> salida = new ArrayList<>();
        escala.agregar("cat", valor, salida::add);
        return salida;
    }

    @Test
    @DisplayName("a bucket is half open: the lower bound belongs to it, the upper bound to the next one")
    void limitesSemiAbiertos() {
        assertThat(ESCALERA.de(9.99).orElseThrow().slug()).isEqualTo("chico");
        assertThat(ESCALERA.de(10).orElseThrow().slug()).isEqualTo("medio");
        assertThat(ESCALERA.de(19.99).orElseThrow().slug()).isEqualTo("medio");
        assertThat(ESCALERA.de(20).orElseThrow().slug()).isEqualTo("grande");
        assertThat(ESCALERA.de(1_000_000).orElseThrow().slug()).isEqualTo("grande");
    }

    @Test
    @DisplayName("a ladder emits the own bucket plus every step from the first one up to it, like capacity")
    void escaleraHastaElPropio() {
        assertThat(rasgos(ESCALERA, 15)).containsExactly(
                "a:cat:tamanio:medio", "a:cat:tamanio:>=chico", "a:cat:tamanio:>=medio");
        assertThat(rasgos(ESCALERA, 5)).containsExactly("a:cat:tamanio:chico", "a:cat:tamanio:>=chico");
        assertThat(rasgos(ESCALERA, 25)).containsExactly("a:cat:tamanio:grande", "a:cat:tamanio:>=chico",
                "a:cat:tamanio:>=medio", "a:cat:tamanio:>=grande");
    }

    @Test
    @DisplayName("plain buckets emit only the own bucket")
    void cubetasSinEscalon() {
        assertThat(rasgos(CUBETAS, 15)).containsExactly("a:cat:tamanio:medio");
    }

    @Test
    @DisplayName("zero, negative and NaN abstain")
    void abstencion() {
        assertThat(rasgos(ESCALERA, 0)).isEmpty();
        assertThat(rasgos(ESCALERA, -3)).isEmpty();
        assertThat(rasgos(ESCALERA, Double.NaN)).isEmpty();
        assertThat(ESCALERA.de(0)).isEmpty();
    }

    @Test
    @DisplayName("buckets must start at zero, touch each other and end open")
    void validaLosTramos() {
        assertThatThrownBy(() -> escalera("x", tramo("a", 1, 5), desde("b", 5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> escalera("x", hasta("a", 5), desde("b", 6)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> escalera("x", hasta("a", 5), tramo("b", 5, 10)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> escalera("x", hasta("a", 5), tramo("b", 5, 5), desde("c", 5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> escalera(" ", desde("a", 0))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> escalera("x")).isInstanceOf(IllegalArgumentException.class);
    }
}

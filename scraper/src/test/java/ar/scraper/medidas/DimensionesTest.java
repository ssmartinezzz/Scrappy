package ar.scraper.medidas;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DimensionesTest {

    private static List<Dimensiones.Dimension> leer(String texto) {
        List<Dimensiones.Dimension> hallado = new ArrayList<>();
        Dimensiones.extraer(texto, hallado::add);
        return hallado;
    }

    @Test
    void ordenaLosLadosYLosPasaAMilimetros() {
        assertThat(leer("colchon 190 x 140 cm")).containsExactly(new Dimensiones.Dimension(1400, 1900));
        assertThat(leer("alfombra 2 x 1.5 m")).containsExactly(new Dimensiones.Dimension(1500, 2000));
        assertThat(leer("placa 30x20mm")).containsExactly(new Dimensiones.Dimension(20, 30));
    }

    @Test
    void sinUnidadNoRegistraNadaPeroConsumeElTexto() {
        List<Dimensiones.Dimension> hallado = new ArrayList<>();
        String residuo = Dimensiones.extraer("juego 4x4 plus", hallado::add);
        assertThat(hallado).isEmpty();
        assertThat(residuo).isEqualTo("juego   plus");
    }

    @Test
    void sinCoincidenciasDevuelveElMismoTexto() {
        String texto = "remera lisa";
        assertThat(Dimensiones.extraer(texto, d -> { })).isSameAs(texto);
    }

    @Test
    void encontrarDevuelveLosNumerosCrudosConSuUnidadSinOrdenarlos() {
        List<Dimensiones.Medida> hallado = new ArrayList<>();
        Dimensiones.encontrar("colchon 190 x80 x18 cm y 0.80x0.18 y 160 x 200", hallado::add);
        assertThat(hallado).containsExactly(
                new Dimensiones.Medida(List.of(190.0, 80.0, 18.0), "cm"),
                new Dimensiones.Medida(List.of(0.8, 0.18), null),
                new Dimensiones.Medida(List.of(160.0, 200.0), null));
    }

    @Test
    void encontrarNoTocaElTextoNiLaSalidaDeExtraer() {
        List<Dimensiones.Medida> hallado = new ArrayList<>();
        Dimensiones.encontrar("juego 4x4 plus", hallado::add);
        assertThat(hallado).containsExactly(new Dimensiones.Medida(List.of(4.0, 4.0), null));
        assertThat(leer("juego 4x4 plus")).isEmpty();
    }
}

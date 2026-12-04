package ar.scraper.medidas;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CantidadesTest {

    private static Map<String, Double> leer(String texto) {
        Map<String, Double> hallado = new LinkedHashMap<>();
        Cantidades.extraer(texto, (dimension, valor) -> hallado.merge(dimension, valor, Math::max));
        return hallado;
    }

    @Test
    void convierteCadaUnidadASuDimensionYFactor() {
        assertThat(leer("ssd 2 tb")).containsEntry("cap", 2048.0);
        assertThat(leer("pote 2.5 kg")).containsEntry("peso", 2500.0);
        assertThat(leer("perfume 100 ml")).containsEntry("vol", 100.0);
        assertThat(leer("botella 1,5 lts")).containsEntry("vol", 1500.0);
        assertThat(leer("fuente 750 w")).containsEntry("pot", 750.0);
        assertThat(leer("tv 55 \"")).containsEntry("pulg", 55.0);
    }

    @Test
    void ignoraUnidadesDesconocidas() {
        assertThat(leer("remera 3 colores")).isEmpty();
    }

    @Test
    void quitaLoLeidoDelTextoYDejaElResto() {
        String residuo = Cantidades.extraer("whey 2 kg chocolate", (d, v) -> { });
        assertThat(residuo).isEqualTo("whey   chocolate");
    }

    @Test
    void sinCoincidenciasDevuelveElMismoTexto() {
        String texto = "remera lisa";
        assertThat(Cantidades.extraer(texto, (d, v) -> { })).isSameAs(texto);
    }

    @Test
    void noLeeElNumeroPegadoAUnaLetraAnterior() {
        assertThat(leer("modelo a5kg")).isEmpty();
    }

    @Test
    void unidadesTieneLaTablaDelAgrupador() {
        assertThat(Unidades.de("lbs")).isEqualTo(new Unidad("peso", 453.6));
        assertThat(Unidades.de("oz")).isEqualTo(new Unidad("vol", 29.57));
        assertThat(Unidades.de("porciones")).isEqualTo(new Unidad("serv", 1));
        assertThat(Unidades.de("inexistente")).isNull();
    }
}

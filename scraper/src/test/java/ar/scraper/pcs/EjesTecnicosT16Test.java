package ar.scraper.pcs;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import static org.assertj.core.api.Assertions.assertThat;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.TipoCooler;

@DisplayName("EjesTecnicos.COOLER — clase de disipador y heatpipes (T16)")
class EjesTecnicosT16Test {

    private static TechSpecs cooler(TipoCooler tipo, int radiadorMm, ClaseDisipador clase, int heatpipes) {
        return TechSpecs.builder()
                .tipoCooler(tipo)
                .radiadorMm(radiadorMm)
                .claseDisipador(clase)
                .heatpipes(heatpipes)
                .build();
    }

    @Test
    @DisplayName("entre dos AIRE, la doble torre gana a la torre simple")
    void entreDosAireGanaLaDobleTorre() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.DOBLE_TORRE, 0),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 0)))
                .isNegative();
    }

    @Test
    @DisplayName("D13: una clase desconocida va última, nunca gana a una torre simple")
    void claseDesconocidaVaUltima() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 0),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.DESCONOCIDA, 0)))
                .isNegative();
    }

    @Test
    @DisplayName("a igual clase, ganan más heatpipes")
    void aIgualClaseGananMasHeatpipes() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 6),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4)))
                .isNegative();
    }

    @Test
    @DisplayName("D13: 0 heatpipes (abstención) va última, nunca gana a un valor declarado")
    void ceroHeatpipesVaUltimo() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 0)))
                .isNegative();
    }

    @Test
    @DisplayName("el ejemplo medido: el cooler barato sin clase ya no gana contra uno con clase real")
    void elCoolerBaratoSinSenalYaNoGanaPorDefecto() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.DESCONOCIDA, 0),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4)))
                .isPositive();
    }

    @Test
    @DisplayName("el tipo sigue mandando por encima de la clase: un líquido sin clase le gana a un aire doble torre")
    void elTipoSigueMandandoPorEncimaDeLaClase() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.LIQUIDO, 0, ClaseDisipador.DESCONOCIDA, 0),
                cooler(TipoCooler.AIRE, 0, ClaseDisipador.DOBLE_TORRE, 6)))
                .isNegative();
    }

    @Test
    @DisplayName("el eje líquido (tipo → radiador) queda intacto: la clase no participa entre dos líquidos")
    void elEjeLiquidoQuedaIntacto() {
        assertThat(EjesTecnicos.COOLER.compare(
                cooler(TipoCooler.LIQUIDO, 360, ClaseDisipador.DESCONOCIDA, 0),
                cooler(TipoCooler.LIQUIDO, 240, ClaseDisipador.DOBLE_TORRE, 6)))
                .isNegative();
    }
}

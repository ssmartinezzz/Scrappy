package ar.scraper.pcs;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import static org.assertj.core.api.Assertions.assertThat;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TipoCooler;

@DisplayName("EjesTecnicos — radiador (COOLER) y watts (FUENTE), fase 9")
class EjesTecnicosFase9Test {

    private static TechSpecs cooler(TipoCooler tipo, int radiadorMm) {
        return TechSpecs.builder().tipoCooler(tipo).radiadorMm(radiadorMm).build();
    }

    private static TechSpecs fuente(Certificacion cert, int watts) {
        return TechSpecs.builder().watts(watts).certificacion(cert).build();
    }

    @Test
    void elTipoSigueMandandoPorEncimaDelRadiador() {
        assertThat(EjesTecnicos.COOLER.compare(cooler(TipoCooler.LIQUIDO, 0), cooler(TipoCooler.AIRE, 0)))
                .isNegative();
    }

    @Test
    void entreDosLiquidasGanaElRadiadorMasGrande() {
        assertThat(EjesTecnicos.COOLER.compare(cooler(TipoCooler.LIQUIDO, 360), cooler(TipoCooler.LIQUIDO, 240)))
                .isNegative();
    }

    @Test
    void unaLiquidaSinRadiadorLegibleVaDespuesDeUnaQueLoDeclara() {
        assertThat(EjesTecnicos.COOLER.compare(cooler(TipoCooler.LIQUIDO, 0), cooler(TipoCooler.LIQUIDO, 240)))
                .isPositive();
    }

    @Test
    void elRadiadorNoReordenaCoolersDeAire() {
        assertThat(EjesTecnicos.COOLER.compare(cooler(TipoCooler.AIRE, 0), cooler(TipoCooler.AIRE, 0))).isZero();
    }

    @Test
    void laCertificacionSigueMandandoPorEncimaDeLosWatts() {
        assertThat(EjesTecnicos.FUENTE.compare(fuente(Certificacion.GOLD, 650), fuente(Certificacion.NINGUNA, 1200)))
                .isNegative();
    }

    @Test
    void entreDosGoldGanaLaDeMasWatts() {
        assertThat(EjesTecnicos.FUENTE.compare(fuente(Certificacion.GOLD, 850), fuente(Certificacion.GOLD, 650)))
                .isNegative();
    }

    @Test
    void unaFuenteSinWattsLegiblesVaDespuesDeUnaQueLosDeclara() {
        assertThat(EjesTecnicos.FUENTE.compare(fuente(Certificacion.GOLD, 0), fuente(Certificacion.GOLD, 550)))
                .isPositive();
    }
}

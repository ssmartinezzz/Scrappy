package ar.scraper.pcs;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

@DisplayName("TechSpecs — marcaChip/generacion/tierChipset/modulos/wifi (pc-builder-deep-taxonomy T3a)")
class TechSpecsTest {

    @Test
    void emptyAbstainsOnTheFiveNewFields() {
        assertThat(TechSpecs.EMPTY.marcaChip()).isEmpty();
        assertThat(TechSpecs.EMPTY.generacion()).isZero();
        assertThat(TechSpecs.EMPTY.tierChipset()).isZero();
        assertThat(TechSpecs.EMPTY.modulos()).isZero();
        assertThat(TechSpecs.EMPTY.wifi()).isFalse();
    }

    @Test
    void canonicalConstructorSetsTheFiveNewFields() {
        TechSpecs t = TechSpecs.builder()
                .socket("AM5")
                .ddr("DDR5")
                .formFactor("MATX")
                .gama(Gama.ALTA)
                .marcaChip("AMD")
                .generacion(5)
                .tierChipset(1)
                .modulos(2)
                .wifi(true)
                .build();

        assertThat(t.marcaChip()).isEqualTo("AMD");
        assertThat(t.generacion()).isEqualTo(5);
        assertThat(t.tierChipset()).isEqualTo(1);
        assertThat(t.modulos()).isEqualTo(2);
        assertThat(t.wifi()).isTrue();
    }

    @Test
    void elevenArgCompatConstructorDefaultsTheFiveNewFieldsToAbstencion() {
        TechSpecs t = TechSpecs.builder()
                .socket("AM4")
                .ddr("DDR4")
                .formFactor("ATX")
                .gama(Gama.MEDIA)
                .certificacion(Certificacion.GOLD)
                .velocidadMhz(3200)
                .tipoAlmacenamiento(TipoAlmacenamiento.NVME)
                .socketsSoportados(List.of("AM4"))
                .build();

        assertThat(t.marcaChip()).isEmpty();
        assertThat(t.generacion()).isZero();
        assertThat(t.tierChipset()).isZero();
        assertThat(t.modulos()).isZero();
        assertThat(t.wifi()).isFalse();
    }
}

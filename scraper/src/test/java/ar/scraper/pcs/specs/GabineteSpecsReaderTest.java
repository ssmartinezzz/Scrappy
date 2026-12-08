package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GabineteSpecsReader — form factor (fase 1) + tamaño de torre (fase 9)")
class GabineteSpecsReaderTest {

    private final GabineteSpecsReader reader = new GabineteSpecsReader();

    private TechSpecs leer(String nombre) {
        return reader.leer(Tokens.de(nombre));
    }

    @Test
    void categoriaEsGabinete() {
        assertThat(reader.categoria()).isEqualTo("Gabinete");
    }

    @Test
    void leeFormFactorEatx() {
        assertThat(leer("OUTLET - Gabinete Xigmatek Pano II Black Full Tower E-ATX - Fan cooler x8").formFactor())
                .isEqualTo("EATX");
    }

    @Test
    void leeFormFactorMatx() {
        assertThat(leer("GABINETE GAMER GIGABYTE C102G M-ATX BLACK").formFactor()).isEqualTo("MATX");
    }

    @Test
    void abstieneElFormFactorCuandoElNombreNoLoDice() {
        assertThat(leer("Gabinete Thermaltake Versa H16 TG Argb Snow White").formFactor()).isEmpty();
    }

    @Test
    void leeMidTower() {
        assertThat(leer("GABINETE ASUS ROG STRIX HELIOS GX601 RGB MID-TOWER EATX NEGRO").tamanioGabinete())
                .isEqualTo(TamanioGabinete.MID);
    }

    @Test
    void leeFullTowerConYSinGuion() {
        assertThat(leer("GABINETE CORSAIR ICUE 7000X RGB TG FULL-TOWER ATX WHITE").tamanioGabinete())
                .isEqualTo(TamanioGabinete.FULL);
        assertThat(leer("OUTLET - Gabinete Xigmatek Pano II Black Full Tower E-ATX").tamanioGabinete())
                .isEqualTo(TamanioGabinete.FULL);
    }

    @Test
    void leeMiniTower() {
        assertThat(leer("Gabinete Corsair Frame 2800x Rs-r Argb Mini-tower Tg Black").tamanioGabinete())
                .isEqualTo(TamanioGabinete.MINI);
    }

    @Test
    void unFullQueNoEsDeTorreNoEsUnFullTower() {
        assertThat(leer("Gabinete Corsair Frame 4000d Mid-tower Tg Full Modular White").tamanioGabinete())
                .isEqualTo(TamanioGabinete.MID);
        assertThat(leer("Gabinete Gamemax Infinity Plus Full TG Vidrio Templado").tamanioGabinete())
                .isEqualTo(TamanioGabinete.DESCONOCIDO);
    }

    @Test
    void abstieneElTamanioCuandoElNombreNoLoDice() {
        assertThat(leer("Gabinete Adata XPG Invader X BTF Black").tamanioGabinete())
                .isEqualTo(TamanioGabinete.DESCONOCIDO);
    }

    @Test
    void elFormFactorYElTamanioSonIndependientes() {
        TechSpecs t = leer("GABINETE CORSAIR ICUE 7000X RGB TG FULL-TOWER ATX WHITE");
        assertThat(t.formFactor()).isEqualTo("ATX");
        assertThat(t.tamanioGabinete()).isEqualTo(TamanioGabinete.FULL);
    }
}

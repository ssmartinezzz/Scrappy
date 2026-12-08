package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RamSpecsReader — velocidadMhz, added in pc-builder-gama T3b (ddr/capacidad/tipoMemoria unchanged)")
class RamSpecsReaderTest {

    private final RamSpecsReader reader = new RamSpecsReader();

    private TechSpecs leer(String nombre) {
        return reader.leer(Tokens.de(nombre));
    }

    @Test
    void categoriaEsRam() {
        assertThat(reader.categoria()).isEqualTo("RAM");
    }

    @Test
    void ddrConUnaDeMasSeLeeIgual() {
        assertThat(leer("Memoria Ram Corsair 8gb Dddr4 3200mhz Vengeance Lpx Black").ddr()).isEqualTo("DDR4");
    }

    @Test
    void velocidadAtadaAlSufijoMhz() {
        var t = leer("Memoria RAM Kingston Fury Beast DDR5 32GB 6000MHz Negra CL36");

        assertThat(t.velocidadMhz()).isEqualTo(6000);
        assertThat(t.ddr()).isEqualTo("DDR5");
        assertThat(t.capacidadGb()).isEqualTo(32);
    }

    @Test
    void velocidadSeparadaDelSufijoMhz() {
        var t = leer("Memoria Ram Kingston 16GB 3200 Mhz DDR4");

        assertThat(t.velocidadMhz()).isEqualTo(3200);
        assertThat(t.ddr()).isEqualTo("DDR4");
    }

    @Test
    void velocidadPeladaAceptadaSoloConWhitelistYDdrDeclarado() {
        var t = leer("MEMORIA 8GB DDR5 6000 KINGSTON FURY BEAST RGB EXPO XMP");

        assertThat(t.velocidadMhz()).isEqualTo(6000);
        assertThat(t.ddr()).isEqualTo("DDR5");
    }

    @Test
    void numeroFueraDeLaWhitelistNoSeLeeComoVelocidad() {
        var t = leer("Memoria RAM Generica DDR4 16GB 2199");

        assertThat(t.velocidadMhz()).isZero();
    }

    @Test
    void numeroPeladoSinDdrDeclaradoNoSeLeeComoVelocidad() {
        var t = leer("Memoria RAM Generica 16GB 3200");

        assertThat(t.velocidadMhz()).isZero();
        assertThat(t.ddr()).isEmpty();
    }

    @Test
    void velocidadPeladaEnElFixtureDeFase1() {
        var t = leer("MEMORIA SODIMM 8GB DDR3 1600 HIKSEMI");

        assertThat(t.velocidadMhz()).isEqualTo(1600);
    }

    @Test
    void sinNingunNumeroCompatibleAbstiene() {
        var t = leer("Memoria RAM Kingston Fury DDR5 CL30");

        assertThat(t.velocidadMhz()).isZero();
    }

    @Test
    void modulosSeLeeDelKitConMultiplicador() {
        var t = leer("Memoria RAM Patriot Viper RGB 32GB (2x16GB) 5600 MHz DDR5");

        assertThat(t.modulos()).isEqualTo(2);
    }

    @Test
    void modulosSeLeeDelKitConMultiplicadorSegundoFixture() {
        var t = leer("Memoria Team DDR4 32GB (2x16GB) 3200MHz T-Force Vulcan Z Grey CL16");

        assertThat(t.modulos()).isEqualTo(2);
    }

    @Test
    void modulosAbstieneEnUnNgbStandaloneSinMultiplicador() {
        var t = leer("Memoria RAM Kingston Fury Beast DDR5 32GB 6000MHz Negra CL36");

        assertThat(t.modulos()).isZero();
    }

    @Test
    void ddr2SeLeeAunqueNoEntreEnNingunaMotherDeHoy() {
        assertThat(leer("Memoria RAM Kimota DDR2 2GB 800MHz").ddr()).isEqualTo("DDR2");
    }
}

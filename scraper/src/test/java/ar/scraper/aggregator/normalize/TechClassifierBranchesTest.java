package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category classification")
@DisplayName("TechClassifier — branches the family chain tests never reach")
class TechClassifierBranchesTest {

    private final TechClassifier classifier = new TechClassifier();

    private String cat(String nombre) {
        return classifier.clasificar(TextoClasificable.de(nombre));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Corsair Fuente 750W 80 Plus Gold Modular|Fuente",
        "Joystick Inalámbrico Sony Dualshock 4 Negro|Joystick",
        "Gamepad Inalámbrico Noga Pc Android|Joystick",
        "Volante Thrustmaster T150 Racing Ps4 Pc|Joystick",
        "Intel Core I5 12400F 4.4Ghz Box|CPU",
        "Kingston Fury Beast Ddr4 16Gb 3200Mhz|RAM",
        "Kit Teclado + Mouse + Mousepad Gamer Redragon|Teclado",
        "Kit Mouse + Teclado + Mousepad Gamer Redragon|Mouse",
        "Combo Auricular + Mouse Pad Gamer Hyperx|Auricular",
    })
    void eachDeviceFromItsOwnWords(String nombre, String esperada) {
        assertThat(cat(nombre)).isEqualTo(esperada);
    }

    @Test
    void aSourceNamedBesideKitchenwareIsNotAPowerSupply() {
        assertThat(cat("Fuente Para Horno De Vidrio Marinex 3 Litros")).isEmpty();
        assertThat(cat("Marinex Fuente De Vidrio Rectangular")).isEmpty();
    }

    @Test
    void anEffectsPedalIsNotAJoystick() {
        assertThat(cat("Pedalera Multiefectos Zoom G3N Guitarra")).isEmpty();
    }

    @Test
    void aCpuAndAMotherboardNamedTogetherNeedAnExplicitBundleMarker() {
        assertThat(cat("Kit Mother Asus B550M Procesador Ryzen 5 5600G")).isEqualTo("Combo de Actualización");
        assertThat(cat("Asus B550M + Ryzen 5 5600G 16GB")).isEqualTo("Combo de Actualización");
        assertThat(cat("Placa Madre Asus B550M Para Procesador Ryzen 5 5600G")).isEqualTo("Motherboard");
    }
}

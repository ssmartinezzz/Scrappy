package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Subcategories")
@DisplayName("HardwareSubcategoryResolver — RAM generation by speed and GPU chip maker")
class HardwareSubcategoryBoundariesTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    private String ram(String nombre) {
        return subs.resolver(nombre, "RAM");
    }

    @Test
    void theSpeedNamesTheGenerationWhenThereIsNoDdrToken() {
        assertThat(ram("Memoria Kingston Fury Beast 16GB 4800 MHz")).isEqualTo("ddr5");
        assertThat(ram("Memoria Kingston Fury Beast 16GB 6000 MHz")).isEqualTo("ddr5");
        assertThat(ram("Memoria Kingston Fury Beast 16GB 4799 MHz")).isEmpty();
        assertThat(ram("Memoria Kingston Fury Beast 16GB 3601 MHz")).isEmpty();
        assertThat(ram("Memoria Kingston Fury Beast 16GB 3600 MHz")).isEqualTo("ddr4");
        assertThat(ram("Memoria Kingston Fury Beast 16GB 2133 MHz")).isEqualTo("ddr4");
        assertThat(ram("Memoria Kingston Fury Beast 16GB 2132 MHz")).isEmpty();
        assertThat(ram("Memoria Kingston Fury Beast 16GB 1867 MHz")).isEmpty();
        assertThat(ram("Memoria Kingston Fury Beast 16GB 1866 MHz")).isEqualTo("ddr3");
        assertThat(ram("Memoria Kingston Fury Beast 16GB 1600 MHz")).isEqualTo("ddr3");
    }

    @Test
    void aDdrTokenWinsOverTheSpeed() {
        assertThat(ram("Memoria Kingston Fury Beast Ddr4 16GB 4800 MHz")).isEqualTo("ddr4");
        assertThat(ram("Memoria Kingston Ddr2 2GB 800 MHz")).isEmpty();
    }

    @Test
    void anIntelArcProNameIsIntelEvenAtTheEndOfTheName() {
        assertThat(subs.resolver("Placa de Video Intel Arc Pro B60 24GB", "GPU")).isEqualTo("intel");
        assertThat(subs.resolver("Placa de Video Intel Arc A770 16GB", "GPU")).isEqualTo("intel");
        assertThat(subs.resolver("Placa de Video Intel Arc Pro", "GPU")).isEmpty();
        assertThat(subs.resolver("Placa de Video Msi Rtx 5060", "GPU")).isEqualTo("nvidia");
        assertThat(subs.resolver("Placa de Video Sapphire Rx 9060 Xt", "GPU")).isEqualTo("amd");
    }
}

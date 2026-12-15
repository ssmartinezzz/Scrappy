package ar.scraper.tipoproducto;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation")
@Feature("Entity key")
@DisplayName("ClaveDeTipo - construir, parsear y comparar")
class ClaveDeTipoTest {

    private static final java.util.function.Predicate<String> VARIANTE = PalabrasDeVariante.de("Mouse");

    @Test
    @DisplayName("parse and render are inverse, trailing empty facets included")
    void idaYVuelta() {
        String texto = "kingston|beast,fury|ddr4|16gb||3200mhz|||";

        assertThat(ClaveDeTipo.parsear(texto).texto()).isEqualTo(texto);
    }

    @Test
    @DisplayName("an omitted facet is compatible, a stated different one is not")
    void facetas() {
        ClaveDeTipo conRed = ClaveDeTipo.parsear("samsung|a16|128gb|4gbram|5g");
        ClaveDeTipo sinRed = ClaveDeTipo.parsear("samsung|a16|128gb|4gbram|");
        ClaveDeTipo otraRed = ClaveDeTipo.parsear("samsung|a16|128gb|4gbram|4g");

        assertThat(conRed.compatible(sinRed, VARIANTE)).isTrue();
        assertThat(conRed.compatible(otraRed, VARIANTE)).isFalse();
    }

    @Test
    @DisplayName("a variant word in the difference blocks the match")
    void palabraDeVariante() {
        ClaveDeTipo comun = ClaveDeTipo.parsear("razer|v3,viper|inalambrico");
        ClaveDeTipo pro = ClaveDeTipo.parsear("razer|pro,v3,viper|inalambrico");
        ClaveDeTipo descriptiva = ClaveDeTipo.parsear("razer|ergonomic,v3,viper|inalambrico");

        assertThat(comun.compatible(pro, VARIANTE)).isFalse();
        assertThat(comun.compatible(descriptiva, VARIANTE)).isTrue();
    }

    @Test
    @DisplayName("different brands never match and merging fills the empty facets")
    void marcaYFusion() {
        ClaveDeTipo a = ClaveDeTipo.parsear("adata|premier|ddr4|16gb||3200mhz|sodimm||");
        ClaveDeTipo b = ClaveDeTipo.parsear("macrovip||ddr4|16gb||3200mhz|sodimm||");
        ClaveDeTipo c = ClaveDeTipo.parsear("adata||ddr4|16gb||3200mhz|sodimm|rgb|");

        assertThat(a.compatible(b, VARIANTE)).isFalse();
        assertThat(a.fusionar(c).texto()).isEqualTo("adata|premier|ddr4|16gb||3200mhz|sodimm|rgb|");
    }

    @Test
    @DisplayName("each side naming a line the other lacks is a contradiction, not an omission")
    void lineasDistintas() {
        ClaveDeTipo master = ClaveDeTipo.parsear("logitech|3s,master,mx|inalambrico");
        ClaveDeTipo anywhere = ClaveDeTipo.parsear("logitech|3s,anywhere,mx|inalambrico");

        assertThat(master.compatible(anywhere, VARIANTE)).isFalse();
    }

    @Test
    @DisplayName("on RAM a missing RGB or kit layout is a different module, a missing form factor is an omission")
    void rgbYKitEnRam() {
        ClaveDeTipo simple = ClaveDeTipo.parsear("kingston|beast,fury|ddr5|32gb||6000mhz|||");
        ClaveDeTipo rgb = ClaveDeTipo.parsear("kingston|beast,fury|ddr5|32gb||6000mhz||rgb|");
        ClaveDeTipo kit = ClaveDeTipo.parsear("kingston|beast,fury|ddr5|32gb|2x16|6000mhz|||");
        ClaveDeTipo dimm = ClaveDeTipo.parsear("kingston|beast,fury|ddr5|32gb||6000mhz|dimm||");

        assertThat(simple.compatible(rgb, PalabrasDeVariante.de("RAM"))).isFalse();
        assertThat(simple.compatible(kit, PalabrasDeVariante.de("RAM"))).isFalse();
        assertThat(simple.compatible(ClaveDeTipo.parsear("kingston|beast,fury|ddr5|32gb||6000mhz|sodimm||"), PalabrasDeVariante.de("RAM"))).isFalse();
        assertThat(simple.compatible(dimm, PalabrasDeVariante.de("RAM"))).isTrue();
    }

    @Test
    @DisplayName("two sets that each carry model codes the other lacks do not match")
    void codigosDistintos() {
        ClaveDeTipo b850 = ClaveDeTipo.parsear("asus|b850,f,gaming,rog,strix|ddr5|wifi");
        ClaveDeTipo b860 = ClaveDeTipo.parsear("asus|b860,f,gaming,rog,strix|ddr5|wifi");

        assertThat(b850.compatible(b860, PalabrasDeVariante.de("Motherboard"))).isFalse();
    }
}

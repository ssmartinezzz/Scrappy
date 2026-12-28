package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@DisplayName("Mate, Valija, Casco and Dock y Hub are read from the noun that opens the name")
class ObjetosPropiosTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Mate Stanley 236ml Dorado | Mate",
            "Bombilla chata acero inoxidable lisa corta | Mate",
            "Yerbera Stanley 500 Grs | Mate",
            "Bolso Matero Northland City Bag | Mate",
            "Set Matero Urbano Completo con Mochila Porta Notebook | Mate",
            "Valija Crossover Xoe 28\" | Valija",
            "Set de Valijas Northtiger Traful 26619/2 | Valija",
            "Casco Ls2 Ff805 Thunder Matt Carbon S | Casco",
            "Casco Bicicleta Overtech OV-31N MTB con Luz LED Azul L | Casco",
            "Casco Kany City Talle L H1C-KL Negro Mate | Casco",
            "Hub USB Tp-Link UH400 Super Speed USB 3.0 4 Puertos | Dock y Hub",
            "Docking Station Lenovo ThinkPad USB-C Gen 2 40AS0090US | Dock y Hub",
            "Adaptador 13-en-1 CASA Hub Pro Max de USB-C a HDMI/VGA/Ethernet | Dock y Hub",
            "Adaptador Multipuerto | Dock y Hub"})
    void reconoce(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "Bombilla Led Filamento Cálida E27 4 W Vintage",
            "Valija Juliana Doctora Chica",
            "Valija Porta Autos X4 Con Circuito Urbano El Duende Azul",
            "Casco de Seguridad Blanco Milenium Libus",
            "Casco De Rugby Gilbert Octane",
            "Kit De Casco Y Protecciones Frozen Elsa",
            "Mochila Moto Semirigida Porta Casco Laicobear 30-48 Lts",
            "Docking Discos M.2 Nvme Ssd Usb 3.2 Rgb Clonacion",
            "Nintendo Switch Dock Set",
            "Sistema Corsair Icue Link Hub Negro",
            "MONITOR 27 ASUS PROART PA27JCV IPS 5K 60HZ HDMI DP HUB USB"})
    void noConfunde(String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isNotIn(ObjetosPropiosReglas.CATEGORIAS);
    }
}

package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category classification")
@Story("short keywords need a word boundary")
@DisplayName("CategoryClassifier — un keyword corto no se come palabras que lo contienen")
class KeywordBoundaryContaminationTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    private String cat(String nombre) {
        return classifier.normalizarCategoria("", nombre);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Camisa Manga Larga Lino Dram Militar',                Camisa",
        "'Pastillas De Freno Sram Orgánica Alum',               Repuesto de Bicicleta",
        "'Calza [ Ingram ] Negro',                              Calza",
        "'Bikini Monogram',                                     Malla",
        "'Memoria Ram Kingston Fury 8GB DDR4 3200MHz',          RAM",
        "'Memoria RAM 16GB DDR5',                               RAM",
    })
    @DisplayName("'ram' no se come Dram, Sram, Ingram ni Monogram")
    void ramNoContaminaPalabrasQueTerminanEnRam(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Buzo Topper Hoodie Urbano Chill Rtc',                 Buzo",
        "'Pantalon Topper Urbano Vivo',                         Pantalón",
        "'Shorts Topper Roy Urbano',                            Short",
        "'Zapatos Nauta - Rodeo Habano',                        Zapato",
        "'Malla Enteriza Negra',                                Malla",
        "'Mallas de Baño Hombre',                               Malla",
        "'Short de Baño Hombre',                                Malla",
    })
    @DisplayName("'malla' no se come 'mallado' y 'bano' no se come 'urbano'")
    void mallaYBanoNoContaminan(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Adaptador Hdmi Hembra A Mini Hdmi',                   Cable",
        "'Antiparras Arena Cobra Core Swipe Mirror',            Lentes",
        "'Toalla adidas de Microfibra Magnética Players Cart',  Otros",
        "'Sports Bra Negro de Mujer',                           Top Deportivo",
        "'Bralette Deportivo Rosa',                             Corpino",
    })
    @DisplayName("'bra' no se come Hembra, Cobra ni Microfibra")
    void braNoContaminaHembraNiCobra(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Cooler CPU ID-Cooling SE-214-XT ARGB',                Cooler",
        "'Cpu Cooler Aerocool Verkho A',                        Cooler",
        "'CPU Cooler Cooler Master Hyper 212 Spectrum V3 ARGB',  Cooler",
        "'Cooler CPU Cougar Poseidon Ultra ARGB 360 Water Cooler',  Cooler",
        "'Procesador AMD Ryzen 9 9900X3D 5.5GHz Turbo AM5',     CPU",
        "'Procesador Intel Core i5 12400F',                     CPU",
    })
    @DisplayName("Un cooler de CPU es un Cooler, no un CPU")
    void coolerDeCpuNoEsCpu(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'MKF Adjustable T-shirt',                              Remera",
        "'Remera Fila Round Neck T Shirt',                      Remera",
        "'MKF Compression Shirt Men',                           Remera",
        "'Over Gym Shirt',                                      Remera",
        "'Gash Shirt',                                          Remera",
        "'Tournament Shirt',                                    Remera",
        "'Camisa Manga Larga Oxford Celeste',                   Camisa",
        "'Lumberjack Shirt',                                    Camisa",
        "'Flannel Shirt Cuadros',                               Camisa",
        "'Chambray Shirt Celeste',                              Camisa",
        "'Denim Shirt Azul',                                    Conjunto",
    })
    @DisplayName("Un 'shirt' sin calificador es una remera; la camisa se nombra")
    void shirtDeportivaNoEsCamisaFormal(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Buti Smart Acido Butírico X60cap Cetogenico Leguilab',        Otros",
        "'Zapatillas adidas de Básquet Believe That 1 Unisex',          Zapatilla",
        "'Gorra adidas Trucker Negra',                                  Gorra",
        "'Baseball Cap Negra',                                          Gorra",
    })
    @DisplayName("'cap' no se come X60cap y 'hat' no se come That")
    void capYHatNoContaminan(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Memoria Ram Merx Ddr3 8gb 1600mhz 1.35v',             RAM",
        "'GABINETE GAMER AUREOX SKOLL ARX 200G',                Gabinete",
        "'Auriculares HyperX Cloud Stinger 2 White',            Auricular",
        "'Zapatillas Salomon Drx Defy',                         Zapatilla",
        "'Placa de Video Nvidia RTX 4060 8GB',                  GPU",
        "'GPU Radeon RX 7600 XT',                               GPU",
    })
    @DisplayName("'rx' no se come Merx, Arx, HyperX ni Drx")
    void rxNoContaminaMerxNiHyperx(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
        "'Hoodie Sunset Circles Black',                         Buzo",
        "'Remera Mindset',                                      Remera",
        "'(CAMPERA) WINDKIT LINE FULL BLACK',                   Campera",
        "'(PANTALÓN) WINDKIT GREEN',                            Pantalón",
        "'BODY ADVANCE Creatina Doypack 300g',                  Creatina",
        "'Zapatillas adidas Dropset 4 De Mujer',                Sneaker",
        "'Conjunto Deportivo Remera y Short',                   Conjunto",
        "'Kit x2 Remeras Basicas',                              Conjunto",
        "'Pack x3 Medias Deportivas',                           Conjunto",
    })
    @DisplayName("'set', 'kit' y 'pack' no se comen Sunset, Windkit ni Doypack")
    void setKitYPackNoContaminan(String nombre, String esperado) {
        assertThat(cat(nombre)).isEqualTo(esperado);
    }
}

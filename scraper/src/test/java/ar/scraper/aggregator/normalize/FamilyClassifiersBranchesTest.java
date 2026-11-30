package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Each row reaches one return of one classifier that only a Spring or Postgres test used to pass through. */
@Epic("Normalization")
@Feature("Category classification")
@DisplayName("Family classifiers — one product per branch, outside the family chain")
class FamilyClassifiersBranchesTest {

    private static String run(FamiliaClassifier classifier, String nombre) {
        return classifier.clasificar(TextoClasificable.de(nombre));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Riñonera Deportiva Nike Heritage|Riñonera",
        "Bufanda Tejida Mujer Invierno|Bufanda",
        "Guantes De Lana Hombre Touch|Guantes",
    })
    void accesorios(String nombre, String esperada) {
        assertThat(run(new AccesoriosClassifier(), nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Bote Inflable Semirígido 3 Personas Con Remos|Kayak y Bote",
        "Kayak Doble Inflable Con Remos|Kayak y Bote",
    })
    void kayakYBote(String nombre, String esperada) {
        assertThat(run(new KayakClassifier(), nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Cloro Granulado Pileta 10 Kg|Químico de Pileta",
        "Flotador Inflable Infantil Pileta Unicornio|Inflable",
    })
    void pileta(String nombre, String esperada) {
        assertThat(run(new PiletaClassifier(), nombre)).isEqualTo(esperada);
    }

    @Test
    void banoCocinaRecognisesTheToiletTank() {
        assertThat(run(new BanoCocinaClassifier(), "Mochila Para Inodoro Con Válvula Y Flapper")).isEqualTo("Sanitario");
        assertThat(run(new BanoCocinaClassifier(), "Mochila Escolar Reforzada")).isEmpty();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Semillas De Tomate Perita Huerta|Semilla",
        "Plantines De Lavanda Maceta 12|Planta",
        "Manguera De Riego 25 Metros Reforzada|Riego",
    })
    void jardin(String nombre, String esperada) {
        assertThat(run(new JardinClassifier(), nombre)).isEqualTo(esperada);
    }

    @Test
    void jardinVetoes() {
        assertThat(run(new JardinClassifier(), "Semillas De Chía Orgánicas 500 g")).isEmpty();
        assertThat(run(new JardinClassifier(), "Planta Artificial Decorativa Living")).isEmpty();
        assertThat(run(new JardinClassifier(), "Manguera Para Aire Comprimido 10 Metros")).isEmpty();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Tapa Ciega Pvc Para Caño 110 Mm|Accesorio de Caño",
        "Tapa Ciega Metálica Para Caja Rectangular|Caja Eléctrica",
        "Regulador De Gas Envasado Garrafa 10 Kg|Regulador de Gas",
        "Plafón Led Embutir 18W Luz Cálida|Iluminación",
    })
    void instalaciones(String nombre, String esperada) {
        assertThat(run(new InstalacionesClassifier(), nombre)).isEqualTo(esperada);
    }

    @Test
    void aLedPanelThatIsAScreenIsNotLighting() {
        assertThat(run(new InstalacionesClassifier(), "Plafón Led Monitor Gamer 4k")).isEmpty();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Barra Olímpica 20 Kg Con Rosca Gimnasio|Pesas",
        "Tobillera Lastrada 2 Kg Par Gimnasio|Pesas",
        "Barra Para Dominadas Amurable Puerta|Accesorio de Fitness",
        "Ladrillo De Yoga Silicona Antideslizante|Accesorio de Fitness",
    })
    void fitness(String nombre, String esperada) {
        assertThat(run(new FitnessClassifier(), nombre)).isEqualTo(esperada);
    }

    @Test
    void bicycleTyresNeedBicycleContext() {
        assertThat(run(new BicicletasClassifier(), "Cubierta Rodado 29 Mtb Pirelli Scorpion")).isEqualTo("Repuesto de Bicicleta");
        assertThat(run(new BicicletasClassifier(), "Cámara Para Bicicleta Rodado 26")).isEqualTo("Repuesto de Bicicleta");
        assertThat(run(new BicicletasClassifier(), "Cubierta Para Auto Rodado 15 Pirelli")).isEmpty();
    }

    @Test
    void paintAndWallpaperAndGates() {
        ConstruccionClassifier c = new ConstruccionClassifier();
        assertThat(run(c, "Papel Tapiz Autoadhesivo Rayas 10 Metros")).isEqualTo("Empapelado");
        assertThat(run(c, "Portón Corredizo Reja 3 Metros")).isEqualTo("Portón");
        assertThat(run(c, "Aerosol Pintura Esmalte Sintético Brillante 400 Ml")).isEqualTo("Pintura");
    }

    @Test
    void decorationFallsBackToBazar() {
        assertThat(run(new TextilDecoClassifier(), "Cuadro Canvas Abstracto 60x40 Living")).isEqualTo("Decoración");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Samsung Galaxy Tab S9 128gb Wifi|Tablet",
        "Samsung Galaxy Book3 Pro 15 Intel Core i7|Notebook",
        "Samsung Galaxy Watch 6 44mm Bluetooth|Reloj",
        "Samsung Galaxy Buds2 Pro Auriculares|Auricular",
    })
    void samsungGalaxyIsNotAlwaysAPhone(String nombre, String esperada) {
        assertThat(run(new CelularClassifier(), nombre)).isEqualTo(esperada);
    }

    @Test
    void aRefurbishedPhoneNeedsAPhoneWord() {
        CelularClassifier c = new CelularClassifier();
        assertThat(run(c, "Reacondicionado Celular Libre 128gb")).isEqualTo("Celular");
        assertThat(run(c, "Reacondicionado Smartphone 128gb Negro")).isEqualTo("Celular");
        assertThat(run(c, "Reacondicionado Iphone 128gb Negro")).isEqualTo("Celular");
        assertThat(run(c, "Reacondicionado Notebook Lenovo 8gb")).isEmpty();
        assertThat(run(c, "Notebook Reacondicionado Celular Dock")).isEmpty();
    }
}

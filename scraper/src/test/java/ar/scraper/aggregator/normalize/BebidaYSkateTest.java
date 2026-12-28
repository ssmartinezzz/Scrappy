package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@DisplayName("Ready-to-drink products are Bebida and skateboards are Patineta y Skate")
class BebidaYSkateTest {

    private final CategoryClassifier classifier = new CategoryClassifier();
    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "OPTIMUM NUTRITION Gold Protein Shake 1 unid de 325ml | Bebidas Proteicas",
            "Optimum Nutrition Gold Standard Shake X4 325ml | Bebidas Proteicas",
            "COMBO 6 Unid PROTEAR Bebida Proteica 20g Aislada - 500ml | Bebidas Proteicas",
            "Baly Energy Drink Proteico Frutas Tropicales 250ml | Bebidas Proteicas",
            "Baly Energy Energizante Sin Azucar Cereza 250ml | Energizantes",
            "Baly Energy Drink Frutas Tropicales 473 Ml | Energizantes",
            "Bebida Energizante Kuchi Sin Azúcar 355ml Lima Limón | Energizantes",
            "Energizante Lata Speed Tropical 473ml | Energizantes",
            "Speed Energizante Unlimited Lata 250 Ml. | Energizantes",
            "Optimum Nutrition Amino Energy Sparkling 355ml - Caja X 12 Unidades | Energizantes"})
    void bebidas(String nombre, String sub) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo("Bebida");
        assertThat(subs.resolver(nombre, "Bebida")).isEqualTo(sub);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "Sport Drink 1 Kg Mervick Lab Bebida Isotónica Sodio Potasio Magnesio Vitaminas",
            "Carbo Energy 540 Gr Ena Bebida Deportiva Isotónica En Polvo Sabor Fruit Punch",
            "Ena Starter Protein 400g En Polvo Desayuno Proteico Shake Bebible",
            "100% Whey Protein X5lbs - Gold Nutrition Sabor Strawberry Shake",
            "OPTIMUM NUTRITION Amino Energy 270g",
            "Gu Roctane Energy Drink 65 Grs",
            "Botella Mezcladora Dehuka 650ml Shaker Proteínas Gym - Violeta",
            "Vaso Vidrio Cerveza Frevo Nadir 320ml Caja X6",
            "Shampoo Energizante Anticaída Con Cafeína 400ml",
            "Agua Micelar Energizante Complejo De Aminoácidos 200ml"})
    void noSonBebidas(String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isNotEqualTo("Bebida");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Patineta con Luces F-104 Bebitos | Patineta y Skate",
            "Skate Doble Cola F-203 | Patineta y Skate",
            "Skate Penny 56 Cm Led Celeste Radost | Patineta y Skate",
            "Skate Isakito + Set Protección | Patineta y Skate",
            "Patineta Skate Longboard Completo Calavera Con Fuego | Patineta y Skate",
            "Super Skate Go Speed Street con Kit de Seguridad Astronauta | Patineta y Skate",
            "Patineta Eléctrica Gadnic Hoverboard Blth 8 Pulgadas Naranja | Monopatín",
            "Monopatin Electrico Gadnic 350W | Monopatín",
            "Zapatillas Head Skate 360 Hombre | Zapatilla Skate",
            "Mochila Vans Skate All Day | Mochila"})
    void skates(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "Tech Deck Patineta Skate de Dedo Bob Esponja",
            "Skate de Dedo Tech Deck"})
    void elSkateDeDedoNoEsUnSkate(String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isNotEqualTo("Patineta y Skate");
    }
}

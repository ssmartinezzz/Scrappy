package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@DisplayName("Stationery, video games and merchandise are not Libro; doses and bars get their supplement categoria")
class LibroYSuplementoReglasTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Album De Fotos Vertigo 13x18 Cm Para 200 Fotos Vgo Tapa Dura | Librería",
            "Rivadavia Cuaderno Tapa Dura 16x21 Verde Claro 50 Hojas | Librería",
            "Dragon Ball: Origins 2 - Nintendo DS | Videojuego",
            "MY HERO ACADEMIA: All's Justice - Nintendo Switch 2 | Videojuego",
            "NARUTO - CHIBI MASTERS WAVE 2 | Otros",
            "Final Fantasy - Button Badge Collection vol. 1 (Blind Box) | Otros",
            "MADOKA MAGICA 01 | Libro",
            "NARUTO 02 | Libro",
            "Berserk Deluxe Tapa Dura | Libro"})
    void libros(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "ENA Muscle Max 90 TABS | Suplemento",
            "DULKRE SPORT CAFEINA 60 CAPS | Suplemento",
            "NATULIV Vitamina D 60 cápsulas | Vitaminas",
            "ENA BCAA 2:1:1 90 CAPS | BCAA",
            "ENA Glutamina 300 GRS | Suplemento",
            "Barras Proteicas Best Whey 49grs - Caja X 12 uni | Barra Proteica",
            "Pre Work Gold Nutrition Pre Entrenamiento 280g Sabor Mango | Pre-Workout",
            "Sport Drink 1 Kg Mervick Lab Bebida Isotónica Sodio Potasio Magnesio | Suplemento",
            "Super Mario - Tarro para galletas (Mushroom Cookie Jar) | Bazar"})
    void suplementos(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "Cafetera Espresso Lavazza Blue Classy Mini LB 300 Capsulas 1250W",
            "Organizador Café 12 Cápsulas 21x12x25 Cm Metal Negro",
            "Lavavajillas Finish 30 Tabletas"})
    void lasCapsulasDeCafeYLasTabletasDeLimpiezaNoSonSuplementos(String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isNotEqualTo("Suplemento");
    }
}

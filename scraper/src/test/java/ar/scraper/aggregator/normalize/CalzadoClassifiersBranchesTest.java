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
@DisplayName("Calzado classifiers — each shoe type on its own, outside the family chain")
class CalzadoClassifiersBranchesTest {

    private final CalzadoClassifier calzado = new CalzadoClassifier();
    private final CalzadoPorModeloClassifier porModelo = new CalzadoPorModeloClassifier();

    private String shoe(String nombre) {
        return calzado.clasificar(TextoClasificable.de(nombre));
    }

    private String sneaker(String nombre) {
        return porModelo.clasificar(TextoClasificable.de(nombre));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Botines Nike Mercurial Vapor 16|Botines",
        "Adidas Copa Pure Fútbol Césped Natural|Botines",
        "Borcego Mujer Plataforma Cuero|Borcego",
        "Timberland Hiking Boot Hombre|Borcego",
        "Pantufla Casa Mujer Polar|Pantufla",
        "Zapato De Vestir Hombre Cuero|Zapato",
        "Mocasín Cuero Hombre Náutico|Mocasin",
        "Sandalia De Tiras Mujer Taco|Sandalia",
        "Ojotas Havaianas Top Hombre|Ojotas",
        "Reef Chancla Hombre Cuero|Ojotas",
        "Reef Slide Hombre Goma|Ojotas",
        "Reef Babucha Mujer Playa|Ojotas",
        "Botas Chelsea Boot Mujer Cuero|Botas",
    })
    void eachShoeFromItsOwnWords(String nombre, String esperada) {
        assertThat(shoe(nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "Copa De Helado Acrílica 300 Ml",
        "Remera Timberland Hombre Algodón",
        "Remera Reef Hombre Algodón",
        "Campera Reef Mujer Rompeviento",
    })
    void aBrandOrAmbiguousWordWithoutShoeContextIsNotAShoe(String nombre) {
        assertThat(shoe(nombre)).isEmpty();
    }

    @Test
    void sneakersFromTheirModelAndTheFoodGuard() {
        assertThat(sneaker("Zapatillas Jordan 1 Retro High Og Hombre")).isEqualTo("Sneaker");
        assertThat(sneaker("Zapatillas Adidas Grand Court 2.0 Mujer")).isEqualTo("Zapatilla Urbana");
        assertThat(sneaker("Gomitas Zapatillas Air Zoom Pegasus 250 g")).isEqualTo("Alimentos");
    }
}

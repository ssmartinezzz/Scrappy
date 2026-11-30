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
@DisplayName("IndumentariaClassifier — each garment on its own, outside the family chain")
class IndumentariaClassifierBranchesTest {

    private final IndumentariaClassifier classifier = new IndumentariaClassifier();

    private String cat(String nombre) {
        return classifier.clasificar(TextoClasificable.de(nombre));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Piloto Impermeable Mujer Con Capucha|Piloto",
        "Camisaco Leñador Hombre Frisado|Camisaco",
        "Saco Sastrero Hombre Slim Fit|Saco",
        "Blazer Oversize Mujer Lino|Saco",
        "Chaleco Polar Hombre Outdoor|Chaleco",
        "Casaca Selección Argentina Afa Titular|Casaca",
        "Jogging Rústico Hombre Algodón|Jogging",
        "Enterito Largo Mujer Lino|Enterito",
        "Pollera Plisada Mujer Midi|Pollera",
        "Blusa Satinada Mujer Manga Larga|Camisa",
        "Tapado Largo Mujer Paño|Campera",
        "Babucha Algodón Mujer|Pantalón",
        "Enteriza Mujer Algodón Manga Larga|Enterito",
        "Chatitas Mujer Cuero Negras|Zapato",
        "Pañuelo De Seda Mujer|Bufanda",
        "Chomba Piqué Hombre Slim|Chomba",
        "Polo Ralph Lauren Slim Fit Hombre|Chomba",
        "Malla Enteriza Mujer Reductora|Malla",
        "Bermuda Baño Hombre Secado Rápido|Malla",
    })
    void eachGarmentFromItsOwnWords(String nombre, String esperada) {
        assertThat(cat(nombre)).isEqualTo(esperada);
    }

    @Test
    void aVetoWordTurnsTheGarmentBackIntoSomethingElse() {
        assertThat(cat("Impermeable Para Techos Membrana Líquida 20 Kg")).isEmpty();
        assertThat(cat("Saco De Dormir Momia Invierno")).isEmpty();
        assertThat(cat("Pañuelo De Papel Descartable Pack")).isEmpty();
    }

    @Test
    void aPoloBrandOnlyMakesAChombaWhenNoAccessoryNounIsPresent() {
        assertThat(cat("Gorra Polo Ralph Lauren Clásica")).isEmpty();
        assertThat(cat("Guantes Polo Ralph Lauren")).isEmpty();
        assertThat(cat("Polo Ralph Lauren Slim Fit Hombre")).isEqualTo("Chomba");
    }

    @Test
    void roofingMeshIsNotASwimsuit() {
        assertThat(cat("Malla Sombra Raschel 4 mts Verde")).isEmpty();
        assertThat(cat("Malla Cima Reforzada 15 cm Obra")).isEmpty();
    }
}

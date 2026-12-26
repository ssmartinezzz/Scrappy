package ar.scraper.aggregator.normalize;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Flint and ENA taxonomy: supplement names without the generic noun")
class FlintEnaTaxonomyTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    @ParameterizedTest(name = "[{index}] {0} ({1}) -> {2}")
    @CsvSource(delimiter = '|', textBlock = """
        Enargy Gel+  Con Cafeína                    | Energía y carbohidratos      | Suplemento
        Enargy Gel - Sin Cafeína                    | Energía y carbohidratos      | Suplemento
        Electrolitos                                | Energía y carbohidratos      | Suplemento
        Carbo Energy                                | Carbohidratos y electrolitos | Suplemento
        Cafeína                                     | Energía y carbohidratos      | Suplemento
        Melena de León                              | Adaptógenos                  | Suplemento
        Trans Resveratrol                           |                              | Suplemento
        Ultra Mass                                  | Proteínas                    | Gainer
        Creatina + Electrolitos                     | Creatinas                    | Creatina
        Plant Protein ®                             | Proteínas                    | Proteína Vegetal
        Isoprot                                     | Proteínas                    | Proteína Isolada
        Leggings Mujer                              |                              | Calza
        Short Hombre                                |                              | Short
        CHOCOLATE BUT FOR REAL - PROTEIN 2 LB       |                              | Proteína
        OMEGA 360 60 CÁPSULAS FLINT – HIGH DHA      |                              | Vitaminas
        COLÁGENO HIDROLIZADO 260g – PURE NEUTRAL    |                              | Colágeno
        """)
    void realNames(String nombre, String cruda, String esperada) {
        assertThat(classifier.normalizarCategoria(cruda, nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "[{index}] {0} -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
        Shampoo Serie Expert Vitamino Color Con Resveratrol | Cuidado del Cabello
        Cafeina En Polvo Pura 99.9% I Anhidra 100g          | Pre-Workout
        Café Molido Sin Cafeína 250g                        | Alimentos
        """)
    void sameWordsOnOtherProducts(String nombre, String esperada) {
        assertThat(classifier.normalizarCategoria(null, nombre)).isEqualTo(esperada);
    }
}

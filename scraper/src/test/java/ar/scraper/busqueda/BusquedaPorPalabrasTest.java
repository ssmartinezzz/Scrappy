package ar.scraper.busqueda;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BusquedaPorPalabras — every word in the name or the brand, in any order")
class BusquedaPorPalabrasTest {

    private static boolean encuentra(String q, String nombre, String marca) {
        return BusquedaPorPalabras.de(q).test(Product.builder().sitio("a").nombre(nombre).precio(1)
                .url("https://a/1").marca(marca).build());
    }

    @ParameterizedTest(name = "\"{0}\" in \"{1}\": {2}")
    @CsvSource(delimiter = '|', value = {
            "1tb kingston nv3   | Ssd M.2 Kingston 1tb Nv3 6000mb/s       | true",
            "nv3 1tb            | HD SSD 1TB KINGSTON SNVS NV3            | true",
            "nv3 2tb            | HD SSD 1TB KINGSTON SNVS NV3            | false",
            "king               | SSD Kingston NV3                        | true",
            "auricular inalámbrico | AURICULAR BT INALAMBRICO             | true",
            "auricular inalambrico | Auricular Bt INALÁMBRICO             | true",
            "1tb                | SSD 11TB                                | false",
            "5tb                | Disco 1.5TB                             | false",
            "5tb                | Disco 1,5 TB                            | false",
            "1.5tb              | Disco 1.5 TB                            | true",
            "1tb                | Combo 11TB + 1TB                        | true",
            "nv3 1 tb           | SSD NV3 1TB                             | true",
            "nv3 1tb            | SSD NV3 1 TB                            | true",
            "nv3 1 tb           | SSD NV3 1  TB Gen4                      | true",
            "1 l                | Pintura 1 Lata                          | false",
            "nv3 1 tb           | SSD NV3 1 TBX                           | false",
            "3060               | Placa RTX3060 12GB                      | true",
            "600                | Ryzen 5 5600                            | false",
            "56                 | Ryzen 5 5600                            | true",
            "ryzen 5 56         | Procesador AMD Ryzen 5 5600             | true",
            "42                 | Zapatilla 42                            | true",
            "tb                 | SSD 1TB                                 | true"})
    void matchesNames(String q, String nombre, boolean esperado) {
        assertThat(encuentra(q, nombre, null)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("one word may come from the brand and another from the name, and a quantity never spans both")
    void brandAndNameTogether() {
        assertThat(encuentra("zapatilla nike", "Zapatilla Air Max", "Nike")).isTrue();
        assertThat(encuentra("zapatilla adidas", "Zapatilla Air Max", "Nike")).isFalse();
        assertThat(encuentra("1 tb", "Disco 1", "TB")).isFalse();
    }

    @Test
    @DisplayName("a repeated word counts once and only the first 20 words are searched")
    void wordLimit() {
        assertThat(BusquedaPorPalabras.de("nike NIKE níke").terminos()).hasSize(1);
        String veinte = IntStream.range(0, 20).mapToObj(i -> "w" + (char) ('a' + i)).collect(Collectors.joining(" "));
        assertThat(encuentra(veinte + " ausente", veinte, null)).isTrue();
        assertThat(encuentra(veinte, veinte.substring(3), null)).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("a blank query is empty and matches everything")
    void blank(String q) {
        assertThat(BusquedaPorPalabras.de(q).estaVacia()).isTrue();
        assertThat(encuentra(q, "Remera", null)).isTrue();
    }
}

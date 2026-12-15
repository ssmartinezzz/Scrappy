package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation")
@Feature("Tipo de producto")
@Story("Footwear and supplements are the same item across stores")
@DisplayName("TipoDeCalzado y TipoDeSuplemento")
class TipoDeCalzadoYSuplementoTest {

    private static final RegistroDeResolutoresDeTipo REGISTRO = RegistroDeResolutoresDeTipo.porDefecto();
    private static final String ZAPATILLA = "Zapatilla";
    private static final String BOTINES = "Botines";
    private static final String ADIDAS = "Adidas";
    private static final String HOMBRE = "hombre";
    private static final String PROTEINA = "Proteína";
    private static final String STAR = "Star Nutrition";

    private static Product p(String categoria, String marca, String genero, String nombre) {
        return REGISTRO.conTipo(Product.builder().sitio(nombre).nombre(nombre).url("https://t/" + nombre).precio(1)
                .categoria(categoria).marca(marca).genero(genero).subCategoria("").build());
    }

    private static String clave(String categoria, String marca, String genero, String nombre) {
        return Optional.ofNullable(p(categoria, marca, genero, nombre).tipo())
                .orElseThrow(() -> new AssertionError("abstained: " + nombre)).identidad();
    }

    @Nested
    @DisplayName("Calzado")
    class Calzado {

        @Test
        @DisplayName("the sport, the material and the gender words of the name do not change the item")
        void mismoModelo() {
            assertThat(clave(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas Vóley adidas Questar 3.0 de Hombre"))
                    .isEqualTo(clave(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas adidas Questar 3 sintético"));
        }

        @Test
        @DisplayName("kids footwear is another item, whatever word the store uses for kids")
        void infantil() {
            String infantil = clave(ZAPATILLA, "Topper", HOMBRE, "Zapatillas Topper Rio Kids Niño");

            assertThat(infantil).isEqualTo(clave(ZAPATILLA, "Topper", "infantil", "Zapatillas Topper Rio Infantil"))
                    .isNotEqualTo(clave(ZAPATILLA, "Topper", HOMBRE, "Zapatillas Topper Rio"));
        }

        @Test
        @DisplayName("the version and the sole separate two boots, and the synonyms of one sole do not")
        void versionYSuela() {
            String tf = clave(BOTINES, ADIDAS, HOMBRE, "Botines adidas Predator League TF");

            assertThat(tf).isEqualTo(clave(BOTINES, ADIDAS, HOMBRE, "Botines adidas Predator League Pasto Artificial"))
                    .isNotEqualTo(clave(BOTINES, ADIDAS, HOMBRE, "Botines adidas Predator League FG"))
                    .isNotEqualTo(clave(BOTINES, ADIDAS, HOMBRE, "Botines adidas Predator Club TF"));
        }

        @Test
        @DisplayName("Nike Jordan and Jordan are one brand, and a name without a brand or a model gets no entity")
        void marcas() {
            assertThat(clave(ZAPATILLA, "Nike", HOMBRE, "Zapatillas Nike Jordan Flight Court"))
                    .isEqualTo(clave(ZAPATILLA, "", HOMBRE, "Zapatillas Jordan Flight Court Hombre"));
            assertThat(p(ZAPATILLA, "", HOMBRE, "Zapatillas Emmet").tipo()).isNull();
            assertThat(p(ZAPATILLA, "Nike", HOMBRE, "Zapatillas Nike Hombre").tipo()).isNull();
            assertThat(p(BOTINES, "Under Armour", HOMBRE, "Campera Under Armour Phantom").tipo()).isNull();
        }
    }

    @Nested
    @DisplayName("Suplementos")
    class Suplementos {

        @Test
        @DisplayName("pounds and grams of one pot are the same weight, and flavour and packaging are not part of the item")
        void mismoPote() {
            assertThat(clave(PROTEINA, STAR, "", "STAR NUTRITION PLATINUM WHEY PROTEIN 2 LBS"))
                    .isEqualTo(clave(PROTEINA, STAR, "", "Suplemento En Polvo Star Nutrition Platinum Whey Protein 907g Sabor Chocolate"));
            assertThat(clave(PROTEINA, "ENA", "", "ENA 100% Whey 2 LIBRAS"))
                    .isEqualTo(clave(PROTEINA, "ENA", "", "Ena 100% Whey Protein 907g"));
        }

        @Test
        @DisplayName("the line, the weight and the purity separate two pots of one brand")
        void otroPote() {
            String platinum = clave(PROTEINA, STAR, "", "Star Nutrition Platinum Whey 2 lb");

            assertThat(platinum).isNotEqualTo(clave(PROTEINA, STAR, "", "Star Nutrition Just Whey 2 lb"))
                    .isNotEqualTo(clave(PROTEINA, STAR, "", "Star Nutrition Platinum Whey 3 kg"))
                    .isNotEqualTo(clave(PROTEINA, STAR, "", "Star Nutrition Platinum Whey Isolate 2 lb"));
            assertThat(clave("Creatina", "ENA", "", "ENA Creatina Monohidrato Creapure 200 GRS"))
                    .isNotEqualTo(clave("Creatina", "ENA", "", "ENA Creatina Micronizada 200 GRS"));
        }

        @Test
        @DisplayName("combos, names without a size and names with two sizes get no entity")
        void seAbstiene() {
            for (String nombre : List.of("Combo Star Nutrition: Whey 907g", "Star Nutrition Platinum Whey",
                    "Star Nutrition Platinum Whey 907g y Creatina 300g")) {
                assertThat(p(PROTEINA, STAR, "", nombre).tipo()).as(nombre).isNull();
            }
        }
    }

    @Test
    @DisplayName("an offer that moves takes along the compatible ones of its group instead of leaving them behind")
    void seMudanJuntas() {
        Product dexter = p(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas adidas Park Street Hombre");
        Product moov = p(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas Running adidas Park Street");
        Product city = p(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas adidas Park Street");
        Product unisex = p(ZAPATILLA, ADIDAS, "unisex", "Zapatillas adidas Park Street Unisex");
        Product otra = p(ZAPATILLA, ADIDAS, HOMBRE, "Zapatillas adidas Questar 4");

        List<List<Product>> reunidos = new AgrupadorPorTipo()
                .reunir(List.of(List.of(dexter, moov), List.of(city, unisex, otra)));

        assertThat(reunidos).hasSize(2);
        assertThat(reunidos.get(0)).containsExactlyInAnyOrder(dexter, moov, city, unisex);
        assertThat(reunidos.get(1)).containsExactly(otra);
    }
}

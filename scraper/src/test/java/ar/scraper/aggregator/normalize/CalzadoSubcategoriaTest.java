package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sub-category")
@DisplayName("Calzado: Botines by the ground they are built for and Ojotas by type")
class CalzadoSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Botines: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Botines adidas Predator League Pasto Artificial Unisex|césped sintético",
            "Botines adidas para Césped Artificial F50 League Unisex|césped sintético",
            "Botines Umbro Chut Society Class de Hombre|césped sintético",
            "Botines Puma Future 7 Play TT|césped sintético",
            "Botines adidas F50 Club Turf Hombre|césped sintético",
            "Botines adidas F50 Hyperfast League Terreno Firme Unisex|campo",
            "Botines adidas Sparkfusion League Terreno Firme/Artificial de Mujer|campo",
            "Botines Con Tapones Nike Vapor 16 Club Fg/Mg Hombre|campo",
            "Botines Con Tapones Umbro Velocita Alchemist Premier Hombre|campo",
            "Botines Nike Mercurial Vapor 16 Academy FG/AG|campo",
            "Botines Umbro Campo Score|campo",
            "Botines Nike Tiempo Legend 8 Club TF FG MG Jr|campo",
            "Botines Puma Future 7 Play AG Hombre|césped sintético",
            "Botines adidas F50 Club para Cancha Cubierta de Niños|futsal",
            "Botines Puma Ultra 5 Play IT|futsal",
            "Botines Topper Stingray Futsal|futsal",
            "Botines adidas Copa Pure III Club Sala|futsal",
    })
    void botines(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Botines")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Botines without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Nike Phantom GX 2 Academy",
            "Botines Umbro Gravity",
            "Botines adidas Predator League Ft Hombre",
            "Botines Rugby adidas Kakari",
            "Botines De Rugby Asics Lethal Flash IT FF 3 De Hombre",
            "Botines Rugby Gilbert Icon 8 Stud SG",
    })
    void botinesSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Botines")).isEmpty();
    }

    @ParameterizedTest(name = "Ojotas: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Ojotas Havaianas Slim Mujer|ojota",
            "Ojotas Rider Dunas VII Hombre sintético|ojota",
            "Ojotas Fila Drifter Basic|ojota",
            "Ojotas Nike Victori One Slide Hombre|slide",
            "Ojotas Rider Street Slide Niño|slide",
            "Ojotas Lacoste Sandalias Serve Slide 0.0|slide",
            "Ojotas Dc Shoes Spray diapositivas Hombre|slide",
            "Sandalias Crocs Classic Clog|clog",
            "Ojotas Crocs Classic Zuecos Niños|clog",
            "Sandalias Rider IV De Niños|sandalia",
            "Sandalias Urbanas Atomik Blushn de Goma Infantil|sandalia",
            "Sandalias Skechers Arch Fit Foamies|sandalia",
    })
    void ojotas(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Ojotas")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Ojotas without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Jibbitz Crocs Disney Goofy",
            "Zapatillas Crocs Santa Cruz",
            "Pantalon Lino Ipanema Raw",
            "Gorra Havaianas Bone Classic Hombre",
    })
    void ojotasSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Ojotas")).isEmpty();
    }

    @ParameterizedTest(name = "subsPosibles of {0}")
    @CsvSource(delimiter = '|', value = {
            "Botines|campo,césped sintético,futsal",
            "Ojotas|clog,ojota,sandalia,slide",
    })
    void vocabulario(String categoria, String esperadas) {
        assertThat(subs.subsPosibles(categoria)).contains(esperadas.split(","));
    }

    @ParameterizedTest(name = "{0} gets no sport sub")
    @CsvSource({"Botines", "Ojotas"})
    void sinDeporte(String categoria) {
        assertThat(subs.subsPosibles(categoria)).doesNotContain("fútbol", "natación", "ciclismo", "running");
    }
}

package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoryGroups;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@DisplayName("CategoryClassifier — construccion and hogar vocabulary")
class ConstruccionHogarCategoryClassifierTest {

    private static final String FIXTURE = "/fixtures/rubros-construccion-hogar/names.tsv";

    private final CategoryClassifier classifier = new CategoryClassifier();

    static Stream<Arguments> realNames() throws IOException {
        List<Arguments> rows = new ArrayList<>();
        try (InputStream in = ConstruccionHogarCategoryClassifierTest.class.getResourceAsStream(FIXTURE)) {
            if (in == null) throw new IOException(FIXTURE + " not found on the classpath");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] c = line.split("\t", 3);
                rows.add(Arguments.of(c[0], c[2], c[1]));
            }
        }
        return rows.stream();
    }

    @ParameterizedTest(name = "[{0}] \"{1}\" -> {2}")
    @MethodSource("realNames")
    @DisplayName("every real product name of the three stores lands in its expected category")
    void realNamesLandInTheirCategory(String site, String nombre, String esperado) {
        assertThat(classifier.normalizarCategoria(null, nombre)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("the fixture is the whole catalog, not a sample")
    void fixtureIsTheWholeCatalog() throws IOException {
        assertThat(realNames().count()).isGreaterThanOrEqualTo(170);
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "'Funda de Silla Pana',                       Funda",
            "'Manta Polar Tejida',                        Manta",
            "'Almohadón Pana Mostaza',                    Almohadón",
            "'Cartucho Adhesivo Sellador 280 ml',         Adhesivo",
            "'Adhesivo Polímero Híbrido Gris 300 ml',     Adhesivo",
            "'Pack de 12 Servilletas Tusor 30x30 Cm',     Mantel",
    })
    @DisplayName("the mis-routes measured before this change")
    void measuredMisroutes(String nombre, String esperado) {
        assertThat(classifier.normalizarCategoria(null, nombre)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "\"{0}\" keeps {1}")
    @CsvSource({
            "'Funda Sobre para Laptop',                                    Mochila",
            "'Funda Celular Samsung Flip Wallet A3 2016 black',            Celular",
            "'Alfombra Para Silla Gamer GXT 715 Trust',                    Silla",
            "'ALFOMBRA GAMER COOLERMASTER FLOOR MAT FM510',                Cooler",
            "'Alfombrilla de escritorio Xl',                               'Mousepad y Mat'",
            "'Lámpara de Piso Led',                                        Iluminación",
            "'Zapatillas Nike Terra Manta',                                Zapatilla",
            "'Combo ASUS Placa de video RTX 5070 12GB PRIME + Fuente ASUS Prime 750W', GPU",
            "'PLACA DE RED ETHERNET TP-LINK TX201 2.5 GIGABIT PCIE',       Networking",
            "'Funda para Silla Gamer Cooler Master',                       Silla",
            "'Chomba adidas Performance Estampado Texturado Hombre',       Chomba",
            "'Alfombra Thermaltake Sim Para Cockpits y Simulador Black',   Otros",
    })
    @DisplayName("look-alike products of other rubros keep their category")
    void lookAlikesAreNotStolen(String nombre, String esperado) {
        assertThat(classifier.normalizarCategoria(null, nombre)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("football boots for artificial turf are not artificial turf")
    void bootsForTurfStayBoots() {
        assertThat(classifier.normalizarCategoria(null,
                "Botines adidas con Lengüeta Plegable y Cordones Elásticos para Césped Artificial PREDATOR Niños"))
                .isEqualTo("Botines");
    }

    @Test
    @DisplayName("the new categories are canonical and grouped by rubro")
    void newCategoriesAreCanonical() {
        assertThat(CategoryGroups.categoriasConstruccion()).containsExactlyInAnyOrder(
                "Placa Decorativa", "Wall Panel", "Vinilo Decorativo", "Piso", "Césped Sintético",
                "Adhesivo", "Moldura", "Planta Artificial",
                "Cemento", "Ladrillo", "Árido", "Hierro", "Impermeabilizante", "Madera", "Tablero",
                "Chapa", "Aislante", "Placa de Yeso", "Perfilería", "Pintura", "Enduido", "Diluyente",
                "Accesorio de Pintura", "Empapelado", "Puerta", "Ventana", "Portón", "Mosquitero",
                "Toldo", "Cerámico", "Porcelanato", "Pastina", "Revestimiento", "Escalera",
                "Caño", "Accesorio de Caño", "Llave de Paso", "Flexible", "Tanque de Agua", "Bomba de Agua",
                "Canaleta", "Regulador de Gas", "Cable Eléctrico", "Llave de Luz", "Térmica", "Caja Eléctrica",
                "Cablecanal", "Ficha y Prolongador", "Iluminación",
                "Lámpara y Aplique", "Lamparita", "Reflector", "Iluminación de Exterior", "Tira LED y Accesorio de Iluminación",
                "Taladro", "Amoladora", "Sierra", "Soldadora", "Hidrolavadora", "Herramienta Eléctrica",
                "Herramienta Manual", "Accesorio de Herramienta", "Lija", "Caja de Herramientas", "Tornillo",
                "Tarugo", "Clavo", "Fijación", "Bisagra", "Cerradura", "Candado", "Herraje", "Cinta Adhesiva",
                "Guante de Trabajo", "Protección Personal", "Soga y Cadena", "Burlete", "Rejilla y Desagüe");
        assertThat(CategoryGroups.categoriasHogar()).containsExactlyInAnyOrder(
                "Almohadón", "Funda", "Manta", "Mantel", "Alfombra", "Respaldo",
                "Sanitario", "Grifería", "Ducha", "Bañera", "Mampara", "Vanitory", "Bacha", "Accesorio de Baño",
                "Mueble", "Placard", "Cama", "Colchón", "Mesa", "Sillón", "Estantería", "Caja y Canasto", "Basurero",
                "Tendedero", "Colgador", "Artículo de Limpieza", "Sistema Modular", "Espejo", "Cortina", "Ropa de Cama",
                "Toalla", "Decoración", "Bazar", "Pila",
                "Planta", "Semilla", "Tierra y Fertilizante", "Maceta", "Riego", "Pulverizador",
                "Cerco y Media Sombra", "Decoración de Jardín", "Herramienta de Jardín", "Máquina de Jardín", "Gazebo y Sombrilla", "Reposera y Hamaca",
                "Mueble de Exterior", "Depósito de Jardín", "Parrilla", "Accesorio de Parrilla", "Carbón y Leña", "Pileta",
                "Inflable", "Químico de Pileta", "Accesorio de Pileta", "Carpa", "Bolsa de Dormir", "Conservadora",
                "Termo y Botella", "Artículo de Camping", "Alimento para Mascota", "Cama para Mascota", "Higiene de Mascota", "Accesorio para Mascota",
                "Lubricante", "Líquido Automotor", "Batería de Auto", "Escobilla de Auto", "Limpieza de Auto", "Accesorio de Auto",
                "Herramienta de Auto", "Seguridad Vial", "Neumático",
                "Mesa de Exterior", "Silla de Exterior", "Sillón de Exterior", "Juego de Jardín", "Juego de Comedor",
                "Mueble de Cocina", "Rack de TV", "Mesa de Luz", "Cómoda y Chifonier", "Biblioteca", "Vajillero y Aparador", "Zapatero", "Seguridad del Hogar", "Mate");
        assertThat(CategoryGroups.categoriasElectrodomesticos()).containsExactlyInAnyOrder(
                "Termotanque", "Calefón", "Calefactor", "Ventilador", "Aire Acondicionado", "Heladera", "Lavarropas",
                "Cocina y Horno", "Campana y Extractor", "Aspiradora", "Pequeño Electrodoméstico",
                "Soporte TV", "Repuesto de Electrodoméstico",
                "Cafetera", "Licuadora y Procesadora", "Batidora y Mixer", "Freidora de Aire", "Pava Eléctrica",
                "Tostadora y Sandwichera", "Plancha y Costura", "Balanza", "Cocina", "Horno", "Anafe", "Microondas",
                "Freezer", "Cava y Exhibidora", "Secarropas", "Lavavajillas", "Campana", "Purificador de Cocina", "Extractor");
        assertThat(CategoryGroups.canonicalCategories())
                .containsAll(CategoryGroups.categoriasConstruccion())
                .containsAll(CategoryGroups.categoriasHogar())
                .containsAll(CategoryGroups.categoriasElectrodomesticos());
    }
}

package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sub-category")
@DisplayName("Puzzles by piece count, board games by type, books by theme and candy inside Alimentos")
class JuegosYLibrosSubcategoryResolverTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
            "Rompecabezas 100 Piezas Bluey|Hasta 100 Piezas",
            "Rompecabezas 101 Piezas Bluey|101 a 500 Piezas",
            "Puzzle 500 pzas Paisaje|101 a 500 Piezas",
            "Puzzle 501 piezas Paisaje|501 a 1000 Piezas",
            "Puzzle Rompecabezas 1.000 Piezas Puente De Londres|501 a 1000 Piezas",
            "Rompecabezas 2000 Piezas Venecia|1001 a 2000 Piezas",
            "Rompecabezas 3000 Piezas Venecia|Más de 2000 Piezas",
            "Set de 2 Rompecabezas Bluey 24 y 136 Piezas|101 a 500 Piezas",
            "Cubic Fun Rompecabeza 3D Big Ben Londres 44 Piezas|Rompecabezas 3D",
            "4D Puzzle - Star Wars R2-D2|Rompecabezas 3D",
            "PRIME 3D - ROMPECABEZAS LENTICULAR DISNEY STITCH 300 PIEZAS|101 a 500 Piezas",
    })
    void rompecabezas(String nombre, String sub) {
        assertThat(subs.resolver(nombre, "Rompecabezas")).isEqualTo(sub);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Juego De Mesa Monopoly Star Wars|Estrategia",
            "Juego De Cartas Monopoly Family Deal|Cartas",
            "Juego De Mesa Catan Energias|Estrategia",
            "Juego De Mesa Ajedrez De Madera 3 En 1|Clásicos",
            "Juego de Mesa Familiar Hasbro Gaming Sorry Clasico para Niños y Adultos|Clásicos",
            "Juego de Mesa Adultos Too Match|Adultos",
            "Juego De Mesa Para Previas Jodita Mood|Adultos",
            "Dixit Quest – Expansión del Juego de Mesa Dixit|Expansiones",
            "Juego De Mesa Metegol De Pie|Mesa de Juego",
            "Super Set de Cartas Póker en Lata con 200 Fichas|Naipes y Póker",
            "Juego De Mesa Pictionary 40 Aniversario|Dibujo y Palabras",
            "Juego De Mesa Memotest de la selva|Infantil y Memoria",
            "Juego De Mesa Preguntados Realidad Aumentada 2|Preguntas y Trivia",
            "Juego De Mesa Jenga Plástico Original|Destreza",
            "Cubo Magico Spiderman 3 X 3|Ingenio",
            "Juego De Mesa Cartas Hilo|Cartas",
    })
    void juegoDeMesa(String nombre, String sub) {
        assertThat(subs.resolver(nombre, "Juego de Mesa")).isEqualTo(sub);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "ONE PIECE 004 - IVREA|Manga",
            "MY HERO ACADEMIA 05|Manga",
            "Los padecientes|Novela",
            "Libro El Poder De Los Hábitos de Charles Duhig|Autoayuda",
            "Libro Finanzas Leo Piccioli|Negocios y Finanzas",
            "Libro Meditaciones Marco Aurelio|Filosofía",
            "Libro Sibo Facundo Pereyra|Salud",
            "The Art of Splatoon Hardcover - 320 páginas|Arte y Guías",
            "Libro Infantil Al Agua Con Gaturro|Infantil y Actividades",
            "STARDEW VALLEY - Before the Farmer Comic|Cómic",
    })
    void libro(String nombre, String sub) {
        assertThat(subs.resolver(nombre, "Libro")).isEqualTo(sub);
    }

    @ParameterizedTest(name = "{1} / {0} has no sub")
    @CsvSource(delimiter = '|', value = {
            "Rompecabezas Magnéticos Animales Y Dinosaurios|Rompecabezas",
            "Juego De Mesa Dodo|Juego de Mesa",
            "Libro 2024|Libro",
            "LA GANEXA Alfajor Pistache 50gr|Alimentos",
            "Barrita Proteica Sabor Caramelos|Alimentos",
    })
    void sinSub(String nombre, String categoria) {
        assertThat(subs.resolver(nombre, categoria)).isEmpty();
    }

    @ParameterizedTest(name = "{0} is candy")
    @CsvSource({"PEZ:Pokemon - Eevee", "Mario Kart Mystery Item Box Candies"})
    void golosinas(String nombre) {
        assertThat(subs.resolver(nombre, "Alimentos")).isEqualTo("Golosinas");
    }

    @ParameterizedTest(name = "{0} / {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Puzzle Bichos 70 pzas|Juego de Mesa|Rompecabezas",
            "Rompecablezas Baby Puzzle Animales Salvajes x5|Juguete|Rompecabezas",
            "Tapete Porta Rompecabezas - 500 a 2000 Piezas|Juego de Mesa|Juego de Mesa",
            "Juego De Mesa Puzzle Pachwork|Juego de Mesa|Juego de Mesa",
            "Juego Didáctico de Madera Tooky Toy Rompecabezas con Formas|Juguete|Juguete",
            "Plato Alimentación Bebé Puzzle|Bazar|Bazar",
    })
    void loQueSeMudaARompecabezas(String nombre, String categoria, String esperada) {
        assertThat(ReubicacionPorNombre.aplicar(categoria, nombre, null)).isEqualTo(esperada);
    }
}

package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sub-category")
@DisplayName("Juguetería: product type for Artículo de Bebé and Figura Coleccionable")
class JugueteriaSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Artículo de Bebé: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cochecito de Paseo Bebesit Ultraplegable 1321TSC Verde|Cochecito y Coche",
            "Coche Travel System Bebesit 1390Ts-F|Cochecito y Coche",
            "Capota Solar Maxi-Cosi para Cochecitos|Accesorio de Cochecito",
            "Parasol para Cochecitos Maxi Cosi|Accesorio de Cochecito",
            "Practicuna Colecho XL Bebesit 2021 Mosquitero|Cuna y Corralito",
            "Corralito Bebe Mawe by Gadnic Plegable|Cuna y Corralito",
            "Moisés Cabin Cot Maxi-Cosi|Cuna y Corralito",
            "Chupete Ultra Soft Philips Avent SCF091/33 6-18M sin BPA 2un|Chupete y Tetina",
            "Clip para chupete Beige|Chupete y Tetina",
            "2 Tetinas Natural Response Philips Avent 0m+ Flujo Lento|Chupete y Tetina",
            "Set Mamadera 260ml + Chupete Avent Brillo Nocturno SCD838/17|Mamadera y Alimentación",
            "Andador con luces y sonidos Infanti Ballena Luminosa azul|Andador y Caminador",
            "Sacaleche Eléctrico Mawe By Gadnic 9 Niveles 4 Modos Portátil|Lactancia",
            "Protector de pezones Philips Avent Mediano|Lactancia",
            "Pañales Premium Soft G|Pañales y Cambiador",
            "Monitor Baby Call Con Camara de Vision Nocturna|Monitor y Baby Call",
            "Baby Monitor Gadnic BMG89 Con Visión Nocturna|Monitor y Baby Call",
            "Traba para Puertas Cajones Safety 1St Adhesive|Seguridad del Hogar",
            "Protector de Esquinas Safety 1St Clearly Soft 4 Unid|Seguridad del Hogar",
            "Gimnasio actividades 5010 Bebesit Llama Celeste|Gimnasio y Juego",
            "Huevito Pebble S Maxi-Cosi|Huevito y Silla de Auto",
            "BASE PARA AUTO FAMILYFIX 360 MAXI COSI|Huevito y Silla de Auto",
            "Booster de comer Infanti Foods Up|Mamadera y Alimentación",
            "Aspirador Nasal Gadnic Eléctrico Automático Silencioso|Higiene y Cuidado",
            "MECEDORA ELÉCTRICA CASSIA MAXI COSI|Mecedora y Hamaca",
    })
    void articuloDeBebe(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Artículo de Bebé")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Artículo de Bebé without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Colchón Suavestar Granja de Zenón 120 x 60 cm",
            "Soporte para teléfono Maxi-Cosi",
            "Set de Regalo Minnie Mouse",
            "Filtros Purificantes de Aire 3 en 1 Maxi-Cosi",
    })
    void articuloDeBebeSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Artículo de Bebé")).isEmpty();
    }

    @ParameterizedTest(name = "Figura Coleccionable: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Amiibo Super Smash Bros. - Kirby|Amiibo",
            "Amiibo Cards Animal Crossing - Series 5 - PACK de 6 Unidades|Amiibo",
            "World of Nintendo - 2.5 inch - Diddy Kong|Figura Mini de Videojuego",
            "Super Wind-Ups World of Nintendo - Koopa Troopa|Figura Mini de Videojuego",
            "RE-MENT - Pokemon Terrarium Collection 15 Blind Box Figure Collection (1 BLIND BOX)|Blind Box y Miniatura",
            "BANDAI SPY X FAMILY MASCOT ANYA FORGER (1 BLIND BOX) - CAJA INDIVIDUAL SORPRESA!|Blind Box y Miniatura",
            "Iron Studios Estatua Wonder Woman DC Trinity 1/4 Legacy Replica|Estatua y Diorama",
            "Iron Studios Diorama Galactus The Fantastic Four 1/20 Demi Art|Estatua y Diorama",
            "Good Smile Fire Emblem Marth Nendoroid Action Figure|Figura Articulada",
            "Figma Overwatch - D.VA|Figura Articulada",
            "Sonic The Hedgehog - Pack 3 (Sonic, Tails, Amy) - Figuras Articuladas 10 cm|Figura Articulada",
            "Gohan Dragon Ball Super Super Hero DXF - Banpresto Figure|Figura de Premio",
            "Megumi Fushiguro chibi - Q posket Petit - Jujutsu Kaisen|Figura de Premio",
    })
    void figuraColeccionable(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Figura Coleccionable")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Figura Coleccionable without a sub (row of another categoria or no type signal): {0}")
    @CsvSource(delimiter = '|', value = {
            "Jujutsu Kaisen - Peluche Banpresto Tomonui Series 1 - Nobara Kugisaki",
            "PACK 10 TOKEN PARA GASHAPONES en HADRIATICA - 10 GACHA TOKEN",
            "MEGA Construx Pokémon Action Figure Building Toys Set, Charizard With 222 Pieces",
            "World of Nintendo Deluxe Bowser Castle Playset (incluye a Bowser)",
            "Iron Studios Figura Gambit & Wolverine X-Men 97 Minico",
            "Iron Studios Figura Red Hulk Captain America Brave New World Minico",
            "BLDR - Chainsaw Man POCHITA - Buildable Action Figure Set (438pcs)",
    })
    void figuraColeccionableSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Figura Coleccionable")).isEmpty();
    }

    @ParameterizedTest(name = "Juguete, Peluche and Juego de Mesa stay without a sub: {0} / {1}")
    @CsvSource(delimiter = '|', value = {
            "Muñeca Rainbow High Fashion Krystal Bailey|Juguete",
            "Hot Wheels Autos Coleccionables 1:43|Juguete",
            "Funko Pop Marvel Spiderman|Juguete",
            "Peluche Squishmallows 20 cm Disney Pumba|Peluche",
            "Juego De Mesa Catan|Juego de Mesa",
            "Rompecabezas Prime 3D 300 Piezas Batman|Juego de Mesa",
    })
    void categoriasSinArbol(String nombre, String categoria) {
        assertThat(subs.resolver(nombre, categoria)).isEmpty();
    }
}

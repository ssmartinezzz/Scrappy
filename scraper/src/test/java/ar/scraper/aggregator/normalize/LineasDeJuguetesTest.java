package ar.scraper.aggregator.normalize;

import ar.scraper.classification.BrandExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Toy and collectible lines: a product line or a franchise plus its maker names the category")
class LineasDeJuguetesTest {

    private final CategoryClassifier classifier = new CategoryClassifier();
    private final SubcategoryResolver subcategorias = new SubcategoryResolver();
    private final BrandExtractor marcas = new BrandExtractor();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Kenner 1997 Star Wars Garindan Figura De Acción Película|Figura Coleccionable",
            "Mattel Cazafantasmas Ghostbusters Ray Stantz + Fantasma Azul|Figura Coleccionable",
            "Figura Warhammer 40k Joytoy Captain Iron Hands 1/18|Figura Coleccionable",
            "Model Kit Rx 78-2 Gundam Ver 3.0 Mg 1/100 Bandai Hobby Japon|Figura Coleccionable",
            "Playmobil My Life Mujer De Compras 71539 Vestido Zapatos|Juguete",
            "Playmobil Country Café Tren Con Huerto 71441 Mesas Niños|Juguete",
            "Jada Hollywood Rides Batman 1989 Batmobile 1:32 Metal|Juguete",
            "Batman Batmobile 1989 Jada 1:24 Metal Keaton Die Cast Bat|Juguete",
            "Hot Wheels Mattel Batman Batmobile Escala 1:64 Varios|Juguete",
            "Mega Construx Pokemon Pikachu Construction Set with Pokeball|Juguete",
            "Auto Rc Carreras Formula Uno F1 Radio Control Veloz|Juguete",
            "Magic Modern Horizons 3 C D Graveyard Overdrive Collector|TCG",
            "Folios Dragon Shield Standard Size (100 Ct.) Colores|TCG",
            "Yu Gi Oh Barajas Modernas Legendarias 2026 Konami Español|TCG",
            "The Walking Dead Juego De Rol Reglas Basicas|Juego de Mesa",
            "Libro Devir El Señor De Los Anillos El Juego De Rol 5e|Libro",
    })
    void nombraLaCategoria(String nombre, String esperada) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} stays {1}")
    @CsvSource(delimiter = '|', value = {
            "Sierra Circular De Mesa Lusqtoff 315 2000w Black Series|Sierra",
            "Gorra Star Wars Darth Vader Hasbro|Gorra",
            "Remera Marvel Universe Iron Man|Remera",
            "Billetera Bordada Nube Naruto Simil Cuero Negra|Billetera",
            "Llavero Playmobil Pirata|Llavero",
            "Kenner Ojotas Mujer Negras|Ojotas",
    })
    void noTocaLoQueNoEsJuguete(String nombre, String esperada) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} is not a card game")
    @CsvSource(delimiter = '|', value = {
            "Pokemon Violet + The Hidden Treasure of Area Zero Bundle (Game+DLC) - US Version",
            "Hasbro Family Monopoly - Pokemon Edition",
    })
    void unBundleNoEsTcg(String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isNotIn("TCG", "Figura Coleccionable");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Model Kit Pokemon Garchomp Carchacrok Coleccion Bandai Hobby|Model Kit",
            "Bandai Gundam Iron Blooded Orphans Barbatos Lupus Rex 1/144|Model Kit",
            "Hot Toys Avengers Iron Man Mark Vi Mms-132 1/6 Escala|Figura Articulada",
            "Nightwing Statue Batman Arkham City Dc Collectibles|Estatua y Diorama",
            "Domez Jazwares Marvel Venom Carnage 566|Blind Box y Miniatura",
            "Dragon Ball Z Gogeta Colosseum Banpresto|Figura de Premio",
    })
    void subDeFigura(String nombre, String esperada) {
        assertThat(subcategorias.resolver(nombre, "Figura Coleccionable")).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Playmobil Porsche 911 Gt3 Cup Modelo 70764|Playmobil",
            "Hot Toys Astro Boy Versión Atom Tezuka Osamu|Hot Toys",
            "Konami Yu-gi-oh! Ancient Guardians Booster Box|Konami",
    })
    void marcaDeJuguetes(String nombre, String esperada) {
        assertThat(marcas.extraer(nombre, "blinktrash", "Juguete", "juguetes")).isEqualTo(esperada);
    }
}

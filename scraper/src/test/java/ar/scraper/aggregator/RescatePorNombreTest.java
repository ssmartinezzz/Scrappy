package ar.scraper.aggregator;

import ar.scraper.aggregator.normalize.MercaderiaDeFranquicia;
import ar.scraper.aggregator.normalize.RescateDeOtros;
import ar.scraper.aggregator.normalize.ReubicacionPorNombre;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Products a store sells without a clear category are rescued by name")
class RescatePorNombreTest {

    private static final String HADRIATICA = "hadriatica";

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "ONE PIECE NETFLIX - Engraved Mug | Bazar",
            "The Legend of Zelda Travel Mug | Termo y Botella",
            "Pac-Man Ghost Sours Candy - Candies | Alimentos",
            "Plush Mario Maker Builder 25cm OFICIAL NINTENDO | Peluche",
            "Super Mario Maker (incluye Libro Idea Book) | Videojuego",
            "Rubber Key Holder Collection Vol. 1 | Llavero",
            "Evangelion Action Eva 01 - Kit | Figura Coleccionable",
            "PRIME 3D - ROMPECABEZAS LENTICULAR DISNEY STITCH ROCK 500 PIEZAS | Rompecabezas",
            "Banjo Kazooie - Golden Jiggy Pin - FANGAMER | Otros",
            "Backpack Hanger MEGAMAN | Llavero",
            "Retro Fighters Brawler64 Bluetooth NSO Edition - White | Joystick",
            "F4F - Metroid Prime - Samus Varia Suit PVC (Standard Edition) | Figura Coleccionable",
            "KIRBY FLEECE THROW BLANKET (manta polar) | Manta",
            "Odin Sphere Leifthrasir: Storybook Edition - PlayStation 4 | ''",
            "Belkin - Nintendo Switch 2 Case w/Integrated Power Bank Charger | ''"})
    void reconoceLaMercaderiaDeFranquicias(String nombre, String categoria) {
        assertThat(MercaderiaDeFranquicia.objeto(HADRIATICA, nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Otros | INUYASHA 01 | Libro",
            "Otros | FINAL FANTASY VII AND VIII REMASTERED TWIN PACK | Videojuego",
            "Otros | Itadori Combination Battle - Jujutsu Kaisen | Figura Coleccionable",
            "Botines | Persona 5 Royal: Phantom Thieves LIMITED EDITION | Videojuego",
            "Malla | One Piece: Burning Blood | Otros",
            "Reloj | RELOJ CASIO VINTAGE 01 | Reloj"})
    void resuelveLoQueQuedoSinCategoria(String previa, String nombre, String categoria) {
        assertThat(MercaderiaDeFranquicia.resolver(HADRIATICA, previa, nombre)).isEqualTo(categoria);
    }

    @Test
    void lasFranquiciasNoTocanOtrosSitios() {
        assertThat(MercaderiaDeFranquicia.objeto("blinktrash", "Gorra Batman Dc Comic")).isEmpty();
        assertThat(MercaderiaDeFranquicia.resolver("blinktrash", "Malla", "One Piece Azul")).isEqualTo("Malla");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Kit Completo Microcemento Recuplast Color Verde 20 Kg | Revestimiento",
            "Albacryl Latex Interior Blanco Mate 10 Lts + Rodillo Wolly Lana 22cm | Pintura",
            "Set de 2 Banquetas Altas Tapizadas Gris Oscuro Regulables para Barra | Silla",
            "Set de 4 Banquetas Plegables Portátiles Reforzadas para Camping Rojas | Silla de Exterior",
            "Cinta Destapa Cañerías 20 Mts El Abuelo | Artículo de Limpieza",
            "Barra En Rollo B10 X 100 Mts Barton | Hierro",
            "WD40 Lubricante Seco Specialist Con Ptfe 226g | Lubricante",
            "Limpiador a vapor Pearl Livington Steam Mop | Otros",
            "Balaustre Metálico 60x75 Cm Negro Sc Metalúrgica | Otros"})
    void rescataLosOtrosDeObraYHogar(String nombre, String categoria) {
        assertThat(RescateDeOtros.aplicar("Otros", nombre, null, producto(nombre, "construccion"))).isEqualTo(categoria);
    }

    @Test
    void elRescateDeObraNoTocaOtrosRubros() {
        String nombre = "Hierro Cuadrado";

        assertThat(RescateDeOtros.aplicar("Otros", nombre, null, producto(nombre, "indumentaria"))).isEqualTo("Otros");
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Placa Decorativa | Hidroesmalte Liquitech Gris Pisos Azulejos Melamina 1L | Pintura",
            "Organización | Limpiador de Pisos Plásticos y Flotantes 900 Ml Suiza | Artículo de Limpieza",
            "Accesorio de Pileta | Diluyente Para Piletas De Plastico Venier 1 L | Diluyente",
            "Pelota | Pelota para Perro 8 Cm Tricolor Pet's Fun | Accesorio para Mascota",
            "Seguridad Vial | Botiquín 45X60 Cm Melamina Blanco Amube | Accesorio de Baño",
            "Seguridad Vial | Botiquín Primeros Auxilios Reglamentario Albocar | Seguridad Vial"})
    void reubicaPorElPrimerSustantivo(String previa, String nombre, String categoria) {
        assertThat(ReubicacionPorNombre.aplicar(previa, nombre, "")).isEqualTo(categoria);
    }

    private static Product producto(String nombre, String rubro) {
        return Product.builder().sitio("somosrex").url("https://x/1").nombre(nombre).rubro(rubro).build();
    }
}

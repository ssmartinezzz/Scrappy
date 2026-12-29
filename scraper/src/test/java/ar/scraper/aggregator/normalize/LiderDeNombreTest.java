package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@DisplayName("Names that open with an unambiguous noun get its category")
class LiderDeNombreTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Set x2 Individuales Sardinas | Mantel",
            "Funda de Acolchado Waffle | Ropa de Cama",
            "ENA Shaker Premium Truemade | Termo y Botella",
            "Cargador Pared Dellorean GaN 140W Display LCD Macbook Pro Notebook | Celular",
            "Llave Combinada 13 Mm Stanley | Herramienta Manual",
            "Stream Deck Elgato MK.2 | Accesorio Gaming",
            "Teclado Mecanico Corsair Galleon 100 Stream Deck 12 Botones | Teclado",
            "Proyector Epson EX9230 3LCD Full HD 1080p 3500 Lúmenes HDMI | TV y Audio",
            "Mini [ Delos ] Negro | Pollera",
            "Gamulán Hermel Choco | Campera",
            "Polera Esencial Gris | Sweater",
            "BERMUDA BIGPUN | Bermuda",
            "JEAN ELASTIZADO (RECTO, OXFORD O CHUPIN) | Jean",
            "PACK X3 MUSCLE TEES | Musculosa",
            "Essential Zippy | Buzo",
            "Crewneck Waffle | Buzo",
            "Remera Crewneck Lisa | Remera",
            "Shorts Cut Off | Short",
            "bidet a tirador viena cromo | Grifería",
            "Essentials socks pack | Medias",
            "Pelota Fox Socks Control N4 Unisex | Pelota",
            "Liam Bag France | Bolso",
            "Mkf Bag Pack | Mochila",
            "Buzo Pullover Hoodie Mujer Ether Boxy | Buzo",
            "COMBO POWER PACK PROTEÍNA VAINILLA + CREATINA | Proteína",
            "Combo Creatina + Omega 3: Creatina Star Nutrition 300 g | Creatina",
            "BSN Syntha 6 ISOLATE 2LB/907G (24 Servicios) | Proteína Isolada",
            "MuscleTech Nitro Tech 1 KG | Proteína",
            "Correa deportiva azul nautico de Apple para caja de 40 mm - M/L | Accesorio Apple",
            "Zapatillas Salomon Ultra Glide 4 | Zapatilla Running",
            "Zapatillas Topper Hallpa Trek | Zapatilla Trekking"})
    void reconoce(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Camiseta River Plate adidas Titular 2026 Hombre | Casaca",
            "Camiseta Puma AC Milan 25/26 Alternativa | Casaca",
            "Camiseta MLB Jersey Ny | Casaca",
            "Camiseta Under Armour Tech Hombre | Remera",
            "Remera adidas River Plate Hombre | Remera"})
    void lasCamisetasDeEquipoSonCasaca(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Uruguay visitante Match 2026/27 | remeras-camisetas | Casaca",
            "Luka Dončić | shorts-bermudas | Short"})
    void leeLaHojaDeNike(String nombre, String hoja, String categoria) {
        assertThat(classifier.normalizarCategoria(hoja, nombre)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Nike ACG Wolf Tree Plus | nike > Unisex > Ropa > pantalones-calzas | Pantalón",
            "Nike Sportswear Windrunner | nike > Mujer > Ropa > pantalones-calzas | Pantalón",
            "Nike Pro Sculpt | nike > Mujer > Ropa > pantalones-calzas | Calza",
            "Nike Pro Tight | nike > Hombre > Ropa > pantalones-calzas | Calza",
            "Nike Pro | dexter > Hombre > Calzas | Calza"})
    void separaPantalonesDeCalzas(String nombre, String ruta, String categoria) {
        assertThat(ReubicacionPorNombre.aplicar("Calza", nombre, ruta)).isEqualTo(categoria);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "EDT Kevingston 20 50 ML | Perfume",
            "EAU Kevingston 1989 Blue 100 ML | Perfume",
            "Eau de Cologne Racing Team 95ml | Perfume",
            "Kevingston nomade  EDT de 50 + Deo 160 ML | Perfume",
            "Desodorante Colbert Noir Edt | Desodorante",
            "Paleta de Padel Adidas Metalbone Pro EDT 2025 | Paleta"})
    void laConcentracionAlInicioEsPerfume(String nombre, String categoria) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(categoria);
    }

    @Test
    void elCorteSinSustantivoEsRemera() {
        assertThat(classifier.normalizarCategoria("", "\"Tech\" Regular Fit")).isEqualTo("Remera");
        assertThat(classifier.normalizarCategoria("", "\"Cammo\" Waffle Cut Off")).isEqualTo("Musculosa");
    }
}

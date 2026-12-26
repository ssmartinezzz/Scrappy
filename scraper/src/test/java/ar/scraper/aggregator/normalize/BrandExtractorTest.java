package ar.scraper.aggregator.normalize;

import ar.scraper.classification.BrandExtractor;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Brand")
@DisplayName("BrandExtractor — brand extraction from product name/site")
class BrandExtractorTest {

    private final BrandExtractor extractor = new BrandExtractor();

    @Test
    void extraerMarcaSinMatchCuradoAbstiene() {
        Allure.parameter("nombre", "Remera Oversize Crop");
        Allure.parameter("sitio", "VCP");
        assertThat(extractor.extraer("Remera Oversize Crop", "VCP")).isEqualTo("");
    }

    @Test
    void extraerMarcaSinMatchYSinSitioRetornaVacio() {
        Allure.parameter("nombre", "Remera Oversize Crop");
        Allure.parameter("sitio", (String) null);
        assertThat(extractor.extraer("Remera Oversize Crop", null)).isEqualTo("");
    }

    @Test
    void extraerMarcaCuradaTieneSiemprePrioridad() {
        Allure.parameter("nombre", "Nike Air Max");
        Allure.parameter("sitio", "VCP");
        assertThat(extractor.extraer("Nike Air Max", "VCP")).isEqualTo("Nike");
    }

    @Test
    void extraerMarcaNoMatcheaDcDentroDeHardcore() {
        Allure.parameter("sitio", "Bullbenny");
        Allure.parameter("nombreJean", "Jean [ Hardcore Desire ] Stone");
        Allure.parameter("nombreCampera", "Campera [ Hardcore Desire ] Stone");
        assertThat(extractor.extraer("Jean [ Hardcore Desire ] Stone", "Bullbenny")).isEqualTo("");
        assertThat(extractor.extraer("Campera [ Hardcore Desire ] Stone", "Bullbenny")).isEqualTo("");
    }

    @Test
    void extraerMarcaNoMatcheaDcDentroDeHdcp() {
        Allure.parameter("nombre", "Cable Display Port 8k 60hz Hdr G-sync Hdcp 3 M Vention");
        Allure.parameter("sitio", "Compragamer");
        assertThat(extractor.extraer("Cable Display Port 8k 60hz Hdr G-sync Hdcp 3 M Vention", "Compragamer"))
                .isEqualTo("");
    }

    @Test
    void extraerMarcaSigueMatcheandoDcComoTokenReal() {
        Allure.parameter("nombreZapatillas", "Zapatillas Dc Court Graffik Ss");
        Allure.parameter("sitioZapatillas", "City");
        Allure.parameter("nombreBotas", "Botas de Invierno Dc Shoes Crisis 2 Hi");
        Allure.parameter("sitioBotas", "Dcshoes");
        assertThat(extractor.extraer("Zapatillas Dc Court Graffik Ss", "City")).isEqualTo("DC");
        assertThat(extractor.extraer("Botas de Invierno Dc Shoes Crisis 2 Hi", "Dcshoes")).isEqualTo("DC");
    }

    @Test
    void extraerMarcaReconoceMarcasDeSuplementos() {
        Allure.parameter("sitio", "Entreno");
        assertThat(extractor.extraer("Proteina Whey ENA Sport 1kg", "Entreno")).isEqualTo("ENA");
        assertThat(extractor.extraer("Whey Protein Gold Nutrition 908g", "Entreno")).isEqualTo("Gold Nutrition");
        assertThat(extractor.extraer("Creatina Star Nutrition 300 gr", "Entreno")).isEqualTo("Star Nutrition");
        assertThat(extractor.extraer("Proteina BSA 1 kg", "Entreno")).isEqualTo("BSA");
        assertThat(extractor.extraer("Creatina Monohidrato Xtrenght 300g", "Entreno")).isEqualTo("Xtrenght");
    }

    @Test
    void extraerMarcaNoMatcheaEnaDentroDeOtraPalabra() {
        Allure.parameter("nombre", "Cadena Buena Onda Acero");
        Allure.parameter("sitio", "Bullbenny");
        assertThat(extractor.extraer("Cadena Buena Onda Acero", "Bullbenny")).isEqualTo("");
    }

    @Test
    void extraerMarcaMatcheaBulksAunqueTambienSeaUnSitio() {
        Allure.parameter("nombre", "Remera Bulks Oversize");
        Allure.parameter("sitio", "Bulks");
        assertThat(extractor.extraer("Remera Bulks Oversize", "Bulks")).isEqualTo("Bulks");
    }

    @Test
    void extraerMarcaMatcheaHarveyAunqueTambienSeaUnSitio() {
        Allure.parameter("nombre", "Soquete Harvey Willys Ozzy Black");
        Allure.parameter("sitio", "Harvey");
        assertThat(extractor.extraer("Soquete Harvey Willys Ozzy Black", "Harvey")).isEqualTo("Harvey Willys");
    }

    @Test
    void extraerMarcaReconoceLosVeinticuatroAgregadosDeMorashop() {
        assertThat(extractor.extraer("Aminoacidos Labs Nutrition 300g", "Morashop")).isEqualTo("Labs Nutrition");
        assertThat(extractor.extraer("Proteina Body Advance Whey 2kg", "Morashop")).isEqualTo("Body Advance");
        assertThat(extractor.extraer("Creatina Grosz Nutrition 300g", "Morashop")).isEqualTo("Grosz Nutrition");
        assertThat(extractor.extraer("Whey Gold Standard Optimum Nutrition 2kg", "Morashop")).isEqualTo("Optimum Nutrition");
        assertThat(extractor.extraer("Creatina Universal Nutrition 300g", "Morashop")).isEqualTo("Universal Nutrition");
        assertThat(extractor.extraer("Bcaa ETH Nutrition 200g", "Morashop")).isEqualTo("ETH Nutrition");
        assertThat(extractor.extraer("Pre Entreno BSN N.O.-Xplode", "Morashop")).isEqualTo("BSN");
        assertThat(extractor.extraer("INTEGRALMEDICA Creatina 300 gr", "Entreno")).isEqualTo("Integralmedica");
        assertThat(extractor.extraer("Quemador Nutrex Lipo-6", "Morashop")).isEqualTo("Nutrex");
        assertThat(extractor.extraer("Suplemento Leguilab Colageno", "Morashop")).isEqualTo("Leguilab");
        assertThat(extractor.extraer("Vitaminas Innovanaturals Multi", "Morashop")).isEqualTo("Innovanaturals");
        assertThat(extractor.extraer("Proteina Mervick Lab Whey", "Morashop")).isEqualTo("Mervick");
        assertThat(extractor.extraer("Suplemento Granger Force", "Morashop")).isEqualTo("Granger");
        assertThat(extractor.extraer("Barra Crudda Cacao", "Morashop")).isEqualTo("Crudda");
        assertThat(extractor.extraer("Creatina Gentech Pro", "Morashop")).isEqualTo("Gentech");
        assertThat(extractor.extraer("Proteina PGN Iso", "Morashop")).isEqualTo("PGN");
        assertThat(extractor.extraer("Vitaminas Orihens Complex", "Morashop")).isEqualTo("Orihens");
        assertThat(extractor.extraer("Suplemento Natulabs Omega3", "Morashop")).isEqualTo("Natulabs");
        assertThat(extractor.extraer("Quemador AMPK Activator", "Morashop")).isEqualTo("AMPK");
        assertThat(extractor.extraer("Suplemento Pont Colageno", "Morashop")).isEqualTo("Pont");
        assertThat(extractor.extraer("Suplemento Natuliv Detox", "Morashop")).isEqualTo("Natuliv");
        assertThat(extractor.extraer("Snack Entrenuts Mix", "Morashop")).isEqualTo("Entrenuts");
        assertThat(extractor.extraer("Pre Entreno Cellucor C4", "Morashop")).isEqualTo("Cellucor");
        assertThat(extractor.extraer("Proteina Diabla Whey", "Morashop")).isEqualTo("Diabla");
        assertThat(extractor.extraer("Suplemento Muecas Whey", "Morashop")).isEqualTo("Muecas");
    }

    @Test
    void extraerMarcaNoMatcheaTokensPeladosRechazadosPorAmbiguos() {
        assertThat(extractor.extraer("Proteina Animal Whey Isolate", "Morashop")).isEqualTo("");
        assertThat(extractor.extraer("The Protein Lab Whey", "Morashop")).isEqualTo("");
        assertThat(extractor.extraer("Suplemento Nutrition Plus 500g", "Morashop")).isEqualTo("");
        assertThat(extractor.extraer("Suplemento Super Mass 5kg", "Morashop")).isEqualTo("");
        assertThat(extractor.extraer("Whey Protein Gold Standard 900g", "Morashop")).isEqualTo("");
        assertThat(extractor.extraer("Musculosa All Star Tank", "Morashop")).isEqualTo("");
    }

    @Test
    void extraerMarcaFlintSoloEnSuplementos() {
        assertThat(extractor.extraer("FLINT Creatina Monohidrato Ultramicronized 300 gr", "Entreno", "Creatina", "suplementos"))
                .isEqualTo("Flint");
        assertThat(extractor.extraer("FLINT ON - DAY FORMULA 60 CÁPSULAS", "Entreno", "Otros", "suplementos")).isEqualTo("Flint");
        assertThat(extractor.extraer("Router Wi-Fi 6 GL.iNet GL-MT6000 Flint 2 Gaming", "Oncity", "Networking", "tecnologia"))
                .isEmpty();
        assertThat(extractor.extraer("Alfombra Lana Beige 160X230 Cm Flint Ivory DT", "Easy", "Alfombra", "hogar")).isEmpty();
        assertThat(extractor.extraer("Creatina Flint 300 gr", "Entreno")).isEmpty();
    }

    @Test
    void extraerMarcaDeJugueteDelNombre() {
        assertThat(extractor.extraer("Funko Pop! Marvel Iron Man 285", "Hadriatica", "Figura Coleccionable", "juguetes"))
                .isEqualTo("Funko");
        assertThat(extractor.extraer("Auto Hot Wheels Mario Kart 1:64", "Oncity", "Juguete", "juguetes"))
                .isEqualTo("Hot Wheels");
        assertThat(extractor.extraer("Juego De Mesa Ruibal Los opuestos", "Oncity", "Juego de Mesa", "juguetes"))
                .isEqualTo("Ruibal");
        assertThat(extractor.extraer("Masa Fisher Price Juego", "Oncity", "Juguete", "juguetes"))
                .isEqualTo("Fisher Price");
    }

    @Test
    void extraerMarcaDeJugueteBastaConLaCategoriaOConElRubro() {
        assertThat(extractor.extraer("Hot Wheels Pista", "Oncity", "Juguete", "hogar")).isEqualTo("Hot Wheels");
        assertThat(extractor.extraer("Hot Wheels Pista", "Oncity", "Otros", "juguetes")).isEqualTo("Hot Wheels");
    }

    @Test
    void extraerMarcaDeJugueteNoSeFiltraAProductosQueNoSonJuguetes() {
        assertThat(extractor.extraer("Remera Barbie Algodon", "Sitio", "Remera", "indumentaria")).isEqualTo("");
        assertThat(extractor.extraer("Mochila Lego Ninjago", "Sitio", "Mochila", "indumentaria")).isEqualTo("");
        assertThat(extractor.extraer("Zapatilla Hot Wheels", "Sitio", "Zapatilla Urbana", "indumentaria")).isEqualTo("");
        assertThat(extractor.extraer("Funko Pop Batman", "Sitio")).isEqualTo("");
    }

    @Test
    void extraerMarcaDeJugueteRespetaElLimiteDePalabra() {
        assertThat(extractor.extraer("Nerfertiti Poster", "Oncity", "Juguete", "juguetes")).isEqualTo("");
        assertThat(extractor.extraer("Legolas Figura", "Oncity", "Juguete", "juguetes")).isEqualTo("");
        assertThat(extractor.extraer("Muñeca Barbiel", "Oncity", "Juguete", "juguetes")).isEqualTo("");
    }

    @Test
    void extraerMarcaDeJugueteNoPisaUnaMarcaQueYaGanaba() {
        assertThat(extractor.extraer("Zapatilla Nike x Lego", "Sitio", "Juguete", "juguetes")).isEqualTo("Nike");
    }

    @Test
    void lasMarcasDeJuguetesSonParteDeMarcas() {
        assertThat(BrandExtractor.MARCAS).contains("Funko", "LEGO", "Mattel").contains("Nike");
    }
}

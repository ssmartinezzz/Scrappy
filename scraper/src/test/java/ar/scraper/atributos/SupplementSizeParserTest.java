package ar.scraper.atributos;

import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplements / Style")
@Story("Supplement size parsing")
@DisplayName("SupplementSizeParser — package size from the product name")
class SupplementSizeParserTest {

    @Test
    void parsesKilos() {
        var t = SupplementSizeParser.parse("Whey Protein 1kg Vainilla");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.MASA);
        assertThat(t.magnitud()).isEqualTo(1000.0);
    }

    @Test
    void parsesGramsSoTheyCompareWithKilos() {
        var gramos = SupplementSizeParser.parse("Whey Protein 908 gr");
        var kilos  = SupplementSizeParser.parse("Whey Protein 1 kg");

        assertThat(gramos.familia()).isEqualTo(kilos.familia());
        assertThat(gramos.magnitud()).isEqualTo(908.0);
        assertThat(kilos.magnitud()).isEqualTo(1000.0);
    }

    @Test
    void parsesPounds() {
        var t = SupplementSizeParser.parse("Whey Protein 2 lb");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.MASA);
        assertThat(t.magnitud()).isCloseTo(907.18, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    void parsesCommaAsDecimalSeparator() {
        var t = SupplementSizeParser.parse("Proteína 1,5 kg");

        assertThat(t.magnitud()).isEqualTo(1500.0);
    }

    @Test
    void parsesDotAsThousandsSeparator() {
        var t = SupplementSizeParser.parse("Creatina 1.000 g");

        assertThat(t.magnitud()).isEqualTo(1000.0);
    }

    @Test
    void takesTheLargestMassWhenTheNameAlsoStatesAServing() {
        var t = SupplementSizeParser.parse("Whey 30g de proteína por porción - pote 1kg");

        assertThat(t.magnitud()).isEqualTo(1000.0);
    }

    @Test
    void countWinsOverMassBecauseMassIsThePerCapsuleDose() {
        var t = SupplementSizeParser.parse("Vitamina C 1000mg x 60 cápsulas");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.CONTEO);
        assertThat(t.magnitud()).isEqualTo(60.0);
    }

    @Test
    void milligramsAreADoseNotAPackageSize() {
        var t = SupplementSizeParser.parse("Vitamina C 1000mg");

        assertThat(t.conocido()).isFalse();
    }

    @Test
    void milligramDoseDoesNotHideARealPackageSize() {
        var t = SupplementSizeParser.parse("Magnesio 500mg - envase 250 g");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.MASA);
        assertThat(t.magnitud()).isEqualTo(250.0);
    }

    @Test
    void parsesVolume() {
        var t = SupplementSizeParser.parse("Aderezo Fit 500 ml");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.VOLUMEN);
        assertThat(t.magnitud()).isEqualTo(500.0);
    }

    @Test
    void reportsUnknownWhenTheNameCarriesNoSize() {
        var t = SupplementSizeParser.parse("Mayonesa Fit");

        assertThat(t.familia()).isEqualTo(FamiliaDeTamanio.DESCONOCIDA);
        assertThat(t.conocido()).isFalse();
    }

    @Test
    void doesNotInventASizeFromABareNumber() {
        var t = SupplementSizeParser.parse("Proteína 100% Whey");

        assertThat(t.conocido()).isFalse();
    }

    @Test
    void nullAndBlankAreUnknown() {
        assertThat(SupplementSizeParser.parse(null).conocido()).isFalse();
        assertThat(SupplementSizeParser.parse("   ").conocido()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "BSN Syntha 6 ISOLATE 2LB/907G (24 Servicios); MASA; 907",
            "INTEGRALMEDICA Creatina 1KG - 200 servicios; MASA; 1000",
            "Colágeno 360 gr 30 Porciones Vits Nutrición; MASA; 360",
            "Creatina Isopure Monohidratada - 500grs x 100 Servicios; MASA; 500"
    })
    void servingsNeverWinOverMassOrVolume(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "EVOGEN Creatine Monohydrate 60 SRV; CONTEO; 60",
            "Whey Gourmet Series 25 Serv Optimum Nutrition Sabor White Chocolate; CONTEO; 25",
            "MYPROTEIN THE Pre Workout 30 Servings; CONTEO; 30",
            "Mervick Whey 80% (75 Dosis); CONTEO; 75"
    })
    void servingsAloneAreACount(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "ENA Creatina Monohidrato 15 sobres x 5g; CONTEO; 15",
            "SIGMA Alfajor Proteico Whey 15g – caja 12unid 63gr c/u; CONTEO; 12",
            "MRS TASTE Caja Barritas de Proteína DDL 12 unidades 600g; CONTEO; 12",
            "Suplemento En Barra Mervicklab Whey Protein Bar Carbohidratos Sabor Banana En Caja De 780g 12 Un; CONTEO; 12",
            "Creatina Monohidratada En Gomitas Sabor Frutos Rojos Frasco Con 60 Unidades 240g Güm; CONTEO; 60"
    })
    void realPiecesWinOverTheMassOfEachOne(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Combo Creatinas Optimum Nutrition 300grs - 2 unidades.; MASA; 600",
            "Combo x2 Amino Energy ON - Aminoácidos 270 Grs; MASA; 540",
            "Optimum Nutrition GS Protein Shake - Pack x 4 unidades de 325ml; VOLUMEN; 1300",
            "Optimum Nutrition GS Protein Shake - 1 UNIDAD de 325ml; VOLUMEN; 325",
            "Optimum Nutrition Gold Standard Shake X4 325ml; VOLUMEN; 1300",
            "COMBO 12 Unid PROTEAR Bebida Proteica 20g Aislada - 500ml; VOLUMEN; 6000"
    })
    void aSmallPackOfContainersIsCountTimesContent(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "RAW Proteína Itholate 2lb 825G - 25 Serv - BIRTHDAY CAKE; MASA; 825",
            "BSN Syntha 6 Clasico 2.91LB/1.32KG (28 Servicios); MASA; 1320",
            "OPTIMUM NUTRITION Amino Energy 585g - 1.29 LB; MASA; 585"
    })
    void theSameContentInTwoSystemsIsTheMetricOne(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Ampk Proteína Batido 20g Botella 330ml Chocolate; VOLUMEN; 330",
            "PROTEAR Bebida Proteica 20g Aislada - 500ml; VOLUMEN; 500"
    })
    void aProteinClaimIsNotASize(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Enargy Gel+ Cafeína 12 Un Ena Sport; CONTEO; 12",
            "NUTREMAX Hydromax Pomelo Display 20u; CONTEO; 20",
            "Barra Proteica Gentech Iron Bar 46g X20u; CONTEO; 20",
            "Energy Bar 16 Uni Ena Sport Proteína Barra Varios Sabores; CONTEO; 16",
            "Lipo Xtreme Quemador De Grasa 60 Comp - Body Advance; CONTEO; 60",
            "RAW Gomitas de creatina monohidrato 30 serv - 120 gummies; CONTEO; 120",
            "NATURE'S BOUNTY Biotin 1000mcg 100 Tablets; CONTEO; 100",
            "ATLHETICA Go Energy Now Gel 10 Sachês; CONTEO; 10",
            "MYPROTEIN Impact Protein Bar 12x64g; CONTEO; 12",
            "ENA Protein Bar Caja x 16; CONTEO; 16",
            "Low Carb Protein Bar Gentech 45g Sin Gluten x10; CONTEO; 10",
            "NATUSVITA Vitamina D3 2.000 UI + K2 MK7 – 60 Mini Softgel; CONTEO; 60",
            "NATURE'S BOUNTY Vitamin E 180mg 120SOFTG; CONTEO; 120"
    })
    void countSpellingsOfTheCatalog(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Isopure Zero Carb Protein 450 GS; MASA; 450",
            "STAR NUTRITION MUTANTMASS 1,5K; MASA; 1500",
            "RAW Creatina Monohidratada 1.275g; MASA; 1275",
            "EVOGEN Carnigen Premium Liquid L-Carnitina 16 FL OZ; VOLUMEN; 473.176",
            "Aloe Vera 100% Natural Natier Bebible 250 cm3; VOLUMEN; 250"
    })
    void otherSpellingsOfMassAndVolume(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "MRS TASTE Aderezo Mrs chicken x 320 gr; MASA; 320",
            "Ena Glutamina Rapida Recuperacion Sabor Neutro Doypack X300gr; MASA; 300"
    })
    void aSizeIsNotReadAsACount(String nombre, FamiliaDeTamanio familia, double magnitud) {
        verificar(nombre, familia, magnitud);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "PROMO 3x2 NATULIV Citrato de Magnesio 260mg Polvo - Alta Biodisponibilidad - Sin Tacc",
            "STAR NUTRITION ESSENTIAL AMINO LIMON 360",
            "Omega 3 Epa & Dha Gentech x 60",
            "Caffeine 200 L-Teanina"
    })
    void anUnclearNumberIsNotASize(String nombre) {
        assertThat(SupplementSizeParser.parse(nombre).conocido()).isFalse();
    }

    @Test
    void aProteinClaimFarFromThePoundsDoesNotReplaceThem() {
        verificar("GHOST Vegan V2 25g Proteina 2,5 LB - 28 Serv / Sin TACC", FamiliaDeTamanio.MASA, 1133.98);
    }

    @Test
    void theContentOfABoxOfBarsIsNeverMultiplied() {
        verificar("DELUXE Barras Proteicas 736g Caja Premium – 4 unidades", FamiliaDeTamanio.CONTEO, 4);
    }

    @Test
    void twoPoundTubsAreAddedUp() {
        verificar("Combo Gold Standard 100% Whey  1.5 lb 2 unid", FamiliaDeTamanio.MASA, 1360.776);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "ENA BCAA 2:1:1 90 CAPS; cápsula",
            "NUTREMAX Prosalts 60 Comprimidos; comprimido",
            "ENA Muscle Max 90 TABS; tableta",
            "NATUSVITA Omega 3 - 60 Softgel; softgel",
            "NATUSVITA Vitamina C Liposomal - Softgel 60caps; softgel",
            "SUMA Electrolitos Pack 30 Sobres; sobre",
            "MYPROTEIN Impact Protein Bar 12x64g; barra",
            "Iron Bar Afa x 12; barra",
            "RAW Gomitas de creatina monohidrato 30 serv - 120 gummies; gomita",
            "Proteína En Gomitas Ivy Bears 70u 5g Proteina; gomita",
            "BSN Syntha 6 ISOLATE 2LB/907G (24 Servicios); porción",
            "Enargy Gel+ Cafeína 12 Un Ena Sport; unidad",
            "Mayonesa Fit; unidad"
    })
    void namesWhatIsCounted(String nombre, String sustantivo) {
        assertThat(SupplementSizeParser.sustantivo(nombre)).isEqualTo(sustantivo);
    }

    private static void verificar(String nombre, FamiliaDeTamanio familia, double magnitud) {
        var t = SupplementSizeParser.parse(nombre);

        assertThat(t.familia()).isEqualTo(familia);
        assertThat(t.magnitud()).isCloseTo(magnitud, org.assertj.core.data.Offset.offset(0.01));
    }
}

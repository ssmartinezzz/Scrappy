package ar.scraper.aggregator.grouping;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation & Grouping")
@Feature("Grouping")
@Story("Name-derived specs")
@DisplayName("NameSpecs — extraction and compatibility")
class NameSpecsTest {

    private static Set<Double> num(String name, String key) {
        return NameSpecs.of(name).numeric.getOrDefault(key, Set.of());
    }

    private static Set<String> txt(String name, String key) {
        return NameSpecs.of(name).text.getOrDefault(key, Set.of());
    }

    private static boolean ok(String a, String b) {
        return NameSpecs.of(a).compatibleWith(NameSpecs.of(b));
    }

    @Test
    void thousandsSeparatorIsFolded() {
        assertThat(num("mouse 20.000 dpi", "dpi")).containsExactly(20000.0);
    }

    @Test
    void gluedInchesAreAUnitButSpacedInIsNot() {
        assertThat(num("monitor 5in", "pulg")).containsExactly(5.0);
        assertThat(num("convertible 2 in 1 5\"", "pulg")).containsExactly(5.0);
    }

    @Test
    void speedsAreNeitherSizeNorCapacity() {
        NameSpecs s = NameSpecs.of("ssd 6000mb/s");
        assertThat(s.text.getOrDefault("talla", Set.of())).isEmpty();
        assertThat(s.numeric).doesNotContainKeys("capmb", "cap");
    }

    @Test
    void multipliedCapacityNeedsNoSpaceAfterX() {
        assertThat(num("ventus 2x 8gb", "cap")).containsExactly(8.0);
        assertThat(num("ram 2x8gb", "cap")).containsExactly(16.0);
        assertThat(num("ram 16gb (2x8gb)", "cap")).containsExactlyInAnyOrder(16.0);
    }

    @Test
    void terabytesAreNormalisedAndM2IsIgnored() {
        assertThat(num("ssd m.2 1tb", "cap")).containsExactly(1024.0);
        assertThat(txt("ssd m.2 1tb", "cod2")).isEmpty();
        assertThat(txt("ssd m2 1tb", "cod2")).isEmpty();
    }

    @Test
    void weightsAndVolumesAreNormalised() {
        assertThat(num("creatina 1.5 kg", "peso")).containsExactly(1500.0);
        assertThat(num("whey 2 lb", "peso")).containsExactly(907.2);
        assertThat(num("botella 24 oz", "vol")).containsExactly(709.7);
        assertThat(num("mochila 25 l", "vol")).containsExactly(25000.0);
        assertThat(num("fuente 650w", "pot")).containsExactly(650.0);
        assertThat(num("creatina 300 caps", "uds")).containsExactly(300.0);
    }

    @Test
    void dimensionsNeedAUnit() {
        assertThat(txt("pad xl (900x400x3mm)", "dim")).containsExactly("400,900");
        assertThat(txt("pad 90x40cm", "dim")).containsExactly("400,900");
        assertThat(txt("kit 2x8", "dim")).isEmpty();
    }

    @Test
    void sizesFromLettersAndTalle() {
        assertThat(txt("pad antideslizante s", "talla")).containsExactly("s");
        assertThat(txt("remera 2xl", "talla")).containsExactly("xxl");
        assertThat(txt("zapatilla talle 42.5", "talle")).containsExactly("42.5");
        assertThat(txt("pad xl (900x400x3mm)", "talla")).containsExactly("xl");
    }

    @Test
    void modelNumbersShortCodesAndTier() {
        assertThat(txt("rtx 5060 ti 8gb", "num")).containsExactly("5060");
        assertThat(txt("rtx 5060 ti 8gb", "tier")).containsExactly("ti");
        assertThat(txt("rtx 5060 8gb", "tier")).containsExactly("-");
        assertThat(txt("mouse r1 pro", "cod2")).containsExactly("r1");
        assertThat(txt("gabinete 4x fan", "cod2")).isEmpty();
        assertThat(txt("gabinete fan x3", "cod2")).isEmpty();
    }

    @Test
    void compatibilityRules() {
        assertThat(ok("whey 2 lb", "whey 907 g")).isTrue();
        assertThat(ok("whey 2 lb", "whey 5 lb")).isFalse();
        assertThat(ok("ssd 1tb", "ssd 1024gb")).isTrue();
        assertThat(ok("ram 16gb 2x8gb", "ram 16gb")).isTrue();
        assertThat(ok("pad s", "pad xl")).isFalse();
        assertThat(ok("pad s", "pad")).isTrue();
        assertThat(ok("ssd 860", "ssd 860 2280")).isTrue();
        assertThat(ok("rtx 5060", "rtx 5080")).isFalse();
        assertThat(ok("mwe v2", "mwe v3")).isFalse();
        assertThat(ok("rtx 5060", "rtx 5060 ti")).isFalse();
        assertThat(ok("katar pro", "katar pro xt")).isTrue();
    }

    @Test
    void versionsNormaliseRomansDecimalsAndIgnoreNoise() {
        assertThat(NameSpecs.of("caven iii").versions).containsExactly("3");
        assertThat(NameSpecs.of("caven 2.0").versions).containsExactly("2");
        assertThat(NameSpecs.of("racer 4.5").versions).containsExactly("4.5");
        assertThat(NameSpecs.of("ssd 512gb 2.5\" sata 3.0 usb 3.2 ddr4").versions).isEmpty();
        assertThat(NameSpecs.of("nike talle 42 v2").versions).isEmpty();
        assertThat(NameSpecs.of("fuente 80 plus bronze 650w").versions).isEmpty();
    }

    @Test
    void versionsCompareBySubsetAndCrossCheckModelNumbers() {
        assertThat(ok("caven 2.0", "caven iii")).isFalse();
        assertThat(ok("caven 2", "caven 2 3")).isTrue();
        assertThat(ok("new balance 80", "new balance 370")).isFalse();
    }

    @Test
    void editionWordsMustBeEqualWhenBothStateThem() {
        assertThat(ok("vapor elite", "vapor club")).isFalse();
        assertThat(ok("vapor elite", "vapor")).isTrue();
        assertThat(ok("viper pro", "viper pro se")).isFalse();
    }

    @Test
    void ghzAndDoubleQuoteInchesAreUnits() {
        assertThat(num("ryzen 5.4ghz", "ghz")).containsExactly(5.4);
        assertThat(num("short 6\" ", "pulg")).containsExactly(6.0);
        assertThat(num("short 7''", "pulg")).containsExactly(7.0);
        assertThat(ok("short launch 6''", "short launch 7''")).isFalse();
    }

    @Test
    void soleComesFromTokensSynonymsAndTrailingIn() {
        assertThat(txt("goletto fg/mg", "suela")).containsExactlyInAnyOrder("fg", "mg");
        assertThat(txt("botin futsal", "suela")).containsExactly("ic");
        assertThat(txt("botin pasto artificial", "suela")).containsExactly("tf");
        assertThat(txt("botin multitapon", "suela")).containsExactly("tf");
        assertThat(txt("predator club in", "suela")).containsExactly("ic");
        assertThat(txt("short under armour launch 5\" 2 in 1", "suela")).isEmpty();
        assertThat(ok("copa fg", "copa tf")).isFalse();
        assertThat(ok("copa fg/mg", "copa fg")).isTrue();
    }

    @Test
    void aUnitNeedsANumberThatIsNotTheTailOfACode() {
        assertThat(num("mouse pad razer gigantus v2 l", "vol")).isEmpty();
        assertThat(txt("mouse pad razer gigantus v2 l", "talla")).containsExactly("l");
        assertThat(num("pack 6x500ml", "vol")).containsExactly(500.0);
        assertThat(num("whey 2 lb", "peso")).containsExactly(907.2);
    }

    @Test
    void sizeWordsAreSizes() {
        assertThat(txt("gigantus v2 large 450x400mm", "talla")).containsExactly("l");
        assertThat(txt("scabbard ii medium", "talla")).containsExactly("m");
        assertThat(txt("mochila small", "talla")).containsExactly("s");
        assertThat(txt("gigantus xlarge", "talla")).containsExactly("xl");
        assertThat(ok("gigantus v2 large", "gigantus v2 xxl")).isFalse();
    }

    @Test
    void genderWordsSplitMenFromWomenAndUnisexAbstains() {
        assertThat(txt("guantes gym essentials 2.0 de mujer", "genero")).containsExactly("mujer");
        assertThat(txt("zapatilla running para dama", "genero")).containsExactly("mujer");
        assertThat(txt("campera essentials de hombre", "genero")).containsExactly("hombre");
        assertThat(txt("botines club fg unisex", "genero")).isEmpty();
        assertThat(ok("charged assert 10 para mujer", "charged assert 10 de hombre")).isFalse();
        assertThat(ok("charged assert 10 para mujer", "charged assert 10")).isTrue();
        assertThat(ok("predator unisex", "predator de hombre")).isTrue();
    }

    @Test
    void eightyPlusRatingIsASpecOnlyNextToEightyPlus() {
        assertThat(txt("fuente asus 750w 80 plus bronze prime", "cert")).containsExactly("bronze");
        assertThat(txt("fuente 650w 80+ gold", "cert")).containsExactly("gold");
        assertThat(txt("remera gold edition", "cert")).isEmpty();
        assertThat(ok("fuente asus 750w 80 plus bronze prime", "fuente asus prime 750w 80 plus gold")).isFalse();
    }

    @Test
    void hardwareLinesMustOverlap() {
        assertThat(txt("water cooler asus tuf lc iii 240", "linea")).containsExactly("tuf");
        assertThat(ok("cooler asus tuf lc iii 240", "cooler asus rog strix lc iii 240")).isFalse();
        assertThat(ok("cooler asus rog ryuo iii 240", "cooler asus rog strix lc iii 240")).isFalse();
        assertThat(ok("cooler asus prime lc 360", "cooler asus prime lc ii 360")).isTrue();
        assertThat(ok("cooler asus prime lc 360", "cooler asus lc 360")).isTrue();
    }

    @Test
    void variantWordsAndSolesMustOverlap() {
        assertThat(txt("zapatillas adidas duramo sl 2", "variante")).containsExactly("sl");
        assertThat(txt("zapatillas nike dunk lo", "variante")).containsExactly("low");
        assertThat(ok("zapatillas adidas duramo sl 2", "zapatillas adidas duramo rc 2")).isFalse();
        assertThat(ok("botin de rugby adidas kakari sg", "botin de rugby adidas kakari rs")).isFalse();
        assertThat(ok("zapatillas puma suede xl", "zapatillas puma suede classic")).isFalse();
        assertThat(ok("zapatillas nike dunk low", "zapatillas nike dunk hi")).isFalse();
        assertThat(ok("zapatillas puma suede classic adp", "zapatillas puma suede classic")).isTrue();
        assertThat(ok("zapatillas adidas duramo sl 2", "zapatillas adidas duramo 2")).isTrue();
        assertThat(ok("botines copa low fg", "botines copa fg")).isTrue();
    }

    @Test
    void lightingRgbAndLcdMustOverlap() {
        assertThat(ok("cooler corsair icue titan link 240 rx rgb", "water cooler corsair icue link titan 240 rx lcd")).isFalse();
        assertThat(ok("cooler corsair titan 240 rx rgb lcd", "cooler corsair titan 240 rx lcd")).isTrue();
        assertThat(ok("teclado corsair k70 rgb", "teclado corsair k70")).isTrue();
    }
    @Test
    void aNameStartingWithItsFirstSeparatorStillGetsNormalised() {
        assertThat(num(".gamer mouse 20.000 dpi", "dpi")).containsExactly(20000.0);
        assertThat(NameSpecs.of("/ssd 6000 mb/s").numeric).doesNotContainKeys("capmb", "cap");
        assertThat(num("xpg spectrix d50 ram 2x8gb", "cap")).containsExactly(16.0);
    }

    @Test
    void multipliedTerabytesScaleBothFactors() {
        assertThat(num("kit 2x1tb", "cap")).containsExactly(2048.0);
    }

    @Test
    void aMatchedDimensionIsConsumedSoItsNumbersAreNotReadAsUnits() {
        assertThat(txt("ventilador 120x25mm", "dim")).containsExactly("25,120");
        assertThat(NameSpecs.of("caja 20x30 kg").numeric).doesNotContainKey("peso");
        assertThat(NameSpecs.of("marco 2x8 pulgadas").numeric).doesNotContainKey("pulg");
    }

    @Test
    void soleSynonymsNeedTheirLeadingNoun() {
        assertThat(txt("botin cancha cubierta", "suela")).containsExactly("ic");
        assertThat(txt("botin pasto sintetico", "suela")).containsExactly("tf");
    }

    @Test
    void aLoneInIsATrailingSole() {
        assertThat(txt("in", "suela")).containsExactly("ic");
    }

    @Test
    void sizeAndModelNumberLengthLimits() {
        assertThat(txt("remera xxxl", "talla")).containsExactly("xxxl");
        assertThat(txt("intel core i7 12700", "num")).containsExactly("12700");
        assertThat(txt("placa rx 580", "num")).containsExactly("580");
        assertThat(txt("placa rtx 3090", "num")).containsExactly("3090");
        assertThat(txt("placa rx 590", "num")).containsExactly("590");
        assertThat(txt("teclado corsair k70", "num")).isEmpty();
        assertThat(txt("placa rx 58", "num")).isEmpty();
        assertThat(txt("placa rx 123456", "num")).isEmpty();
    }

    @Test
    void shortCodesAreOneLetterAndOneDigitInEitherOrder() {
        for (String code : new String[] {"a1", "z1", "0a", "9a", "1a", "1z", "a0", "a9", "r1", "9z"}) {
            assertThat(txt("mouse " + code + " pro", "cod2")).as(code).containsExactly(code);
        }
        for (String notCode : new String[] {"ab", "12", "zz", "00", "99", "aa"}) {
            assertThat(txt("mouse " + notCode + " pro", "cod2")).as(notCode).isEmpty();
        }
    }

    @Test
    void aDigitAloneIsStillAVersionAndAGluedUnitStillParses() {
        assertThat(NameSpecs.of("0").versions).containsExactly("0");
        assertThat(NameSpecs.of("9").versions).containsExactly("9");
        assertThat(num("x5kg", "peso")).containsExactly(5000.0);
        assertThat(num("pote 9kg", "peso")).containsExactly(9000.0);
        assertThat(num("pote 0kg", "peso")).containsExactly(0.0);
    }

    @Test
    void everyRomanNumeralFormIsRecognisedOnItsOwn() {
        assertThat(NameSpecs.of("juego fifa ii").versions).containsExactly("2");
        assertThat(NameSpecs.of("juego fifa iii").versions).containsExactly("3");
        assertThat(NameSpecs.of("juego fifa iv").versions).containsExactly("4");
        assertThat(NameSpecs.of("juego fifa vi").versions).containsExactly("6");
        assertThat(NameSpecs.of("juego fifa vii").versions).containsExactly("7");
        assertThat(NameSpecs.of("juego fifa viii").versions).containsExactly("8");
        assertThat(NameSpecs.of("juego fifa ix").versions).containsExactly("9");
    }

    @Test
    void partiallyOverlappingSizesAreCompatibleButPartialModelCodesAreNot() {
        assertThat(ok("remera lisa m/l", "remera lisa s/m")).isTrue();
        assertThat(ok("remera lisa m/l", "remera lisa xs/s")).isFalse();
        assertThat(ok("mouse a1 b2", "mouse a1")).isTrue();
        assertThat(ok("mouse a1 b2", "mouse a1 c3")).isFalse();
    }

    @Test
    void numbersExactlyFourPercentApartAreStillTheSameSpec() {
        assertThat(ok("fuente gamemax 500w", "fuente gamemax 480w")).isTrue();
        assertThat(ok("fuente gamemax 500w", "fuente gamemax 479w")).isFalse();
    }
}

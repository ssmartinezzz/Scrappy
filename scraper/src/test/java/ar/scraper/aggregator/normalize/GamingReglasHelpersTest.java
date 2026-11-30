package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category classification")
@DisplayName("GamingReglas and MousepadReglas — token and kit helpers")
class GamingReglasHelpersTest {

    @Test
    void tokensKeepOnlyLettersAndDigitsSeparatedBySingleSpaces() {
        assertThat(GamingReglas.tokens("az09")).isEqualTo(" az09 ");
        assertThat(GamingReglas.tokens(" mouse-pad (rgb) ")).isEqualTo(" mouse pad rgb ");
        assertThat(GamingReglas.tokens("ps5/ps4")).isEqualTo(" ps5 ps4 ");
        assertThat(GamingReglas.tokens("a")).isEqualTo(" a ");
        assertThat(GamingReglas.tokens("")).isEqualTo("  ");
        assertThat(GamingReglas.tokens("---")).isEqualTo("  ");
    }

    @Test
    void tokensOfAnUpperCaseNameAreTheTokensOfTheLowerCaseName() {
        assertThat(GamingReglas.tokens("PS5 Mouse-Pad (RGB)")).isEqualTo(GamingReglas.tokens("ps5 mouse-pad (rgb)"))
                .isEqualTo(" ps5 mouse pad rgb ");
    }

    @Test
    void aTextCanNameAPlatformOnlyIfOneOfItsWordsStartsAPlatformPhrase() {
        assertThat(GamingReglas.puedeNombrarPlataforma(GamingReglas.tokens("joystick xbox inalambrico"))).isTrue();
        assertThat(GamingReglas.puedeNombrarPlataforma(GamingReglas.tokens("fifa 25 playstation 5"))).isTrue();
        assertThat(GamingReglas.puedeNombrarPlataforma(GamingReglas.tokens("mario kart nintendo switch"))).isTrue();
        assertThat(GamingReglas.puedeNombrarPlataforma(GamingReglas.tokens("remera lisa algodon"))).isFalse();
        assertThat(GamingReglas.puedeNombrarPlataforma(GamingReglas.tokens("auriculares con cable"))).isFalse();
    }

    @Test
    void aKitNamesTheFirstPeripheralItContains() {
        assertThat(MousepadReglas.categoriaDelPaquete(TextoClasificable.de("Kit Teclado + Mouse + Mousepad Gamer"))).isEqualTo("Teclado");
        assertThat(MousepadReglas.categoriaDelPaquete(TextoClasificable.de("Kit Mouse + Mousepad + Teclado Gamer"))).isEqualTo("Mouse");
        assertThat(MousepadReglas.categoriaDelPaquete(TextoClasificable.de("Combo Headset + Mouse Pad Gamer"))).isEqualTo("Auricular");
        assertThat(MousepadReglas.categoriaDelPaquete(TextoClasificable.de("Combo Auriculares + Mouse Pad Gamer"))).isEqualTo("Auricular");
        assertThat(MousepadReglas.categoriaDelPaquete(TextoClasificable.de("Mousepad Gamer Grande Rgb"))).isEmpty();
    }

    @Test
    void aPadSoldWithAnotherPeripheralIsAKit() {
        assertThat(MousepadReglas.esPaquete(TextoClasificable.de("Kit Teclado + Mouse + Mousepad Gamer"))).isTrue();
        assertThat(MousepadReglas.esPaquete(TextoClasificable.de("Combo Mousepad Y Webcam Full Hd"))).isTrue();
        assertThat(MousepadReglas.esPaquete(TextoClasificable.de("Mousepad Gamer Grande Rgb"))).isFalse();
        assertThat(MousepadReglas.esPaquete(TextoClasificable.de("Combo Mousepad Gamer Pack x2"))).isFalse();
    }
}

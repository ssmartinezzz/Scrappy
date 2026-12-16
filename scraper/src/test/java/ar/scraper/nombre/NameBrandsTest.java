package ar.scraper.nombre;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation & Grouping")
@Feature("Grouping")
@Story("Brand from the name")
@DisplayName("NameBrands — brands named inside a title")
class NameBrandsTest {

    @Test
    void singleWordBrandsAreFoundAtEitherEndOfTheAlphabet() {
        assertThat(NameBrands.of("notebook asus vivobook")).containsExactly("asus");
        assertThat(NameBrands.of("placa de video zotac gaming")).containsExactly("zotac");
        assertThat(NameBrands.of("placa inno3d rtx")).containsExactly("inno3d");
        assertThat(NameBrands.of("joystick 8bitdo pro")).containsExactly("8bitdo");
    }

    @Test
    void aBrandGluedToDigitsOrLettersIsAnotherWord() {
        assertThat(NameBrands.of("modelo hp0")).isEmpty();
        assertThat(NameBrands.of("modelo hp9")).isEmpty();
        assertThat(NameBrands.of("modelo asus0")).isEmpty();
        assertThat(NameBrands.of("modelo asus9")).isEmpty();
        assertThat(NameBrands.of("modelo asusx")).isEmpty();
    }

    @Test
    void aliasesCollapseToTheCanonicalBrand() {
        assertThat(NameBrands.of("memoria adata xpg spectrix")).containsExactlyInAnyOrder("adata");
        assertThat(NameBrands.of("placa aorus elite")).containsExactly("gigabyte");
    }

    @Test
    void twoWordBrandsAreFoundWhenAdjacent() {
        assertThat(NameBrands.of("cooler master hyper 212")).containsExactly("cooler master");
        assertThat(NameBrands.of("gabinete lian li o11")).containsExactly("lian li");
        assertThat(NameBrands.of("gabinete be quiet pure base")).containsExactly("be quiet");
        assertThat(NameBrands.of("gabinete fractal design north")).containsExactly("fractal design");
        assertThat(NameBrands.of("cooler id-cooling se 224")).containsExactly("id-cooling");
        assertThat(NameBrands.of("teclado mars gaming mk")).containsExactly("mars gaming");
    }

    @Test
    void twoWordBrandsUseTheirCanonicalAlias() {
        assertThat(NameBrands.of("disco western digital blue")).containsExactly("wd");
        assertThat(NameBrands.of("memoria team group delta")).containsExactly("teamgroup");
        assertThat(NameBrands.of("router tp-link archer")).containsExactly("tplink");
        assertThat(NameBrands.of("router tp link archer")).containsExactly("tplink");
    }

    @Test
    void theTwoWordsMustBeNeighboursAndFormAKnownBrand() {
        assertThat(NameBrands.of("cooler boost master")).isEmpty();
        assertThat(NameBrands.of("cooler x master")).isEmpty();
        assertThat(NameBrands.of("cooler  master")).isEmpty();
        assertThat(NameBrands.of("master cooler")).isEmpty();
        assertThat(NameBrands.of("lian lee o11")).isEmpty();
        assertThat(NameBrands.of("western union")).isEmpty();
        assertThat(NameBrands.of("be loud")).isEmpty();
    }

    @Test
    void canonicaMapsAliasesAndKeepsUnknownBrands() {
        assertThat(NameBrands.canonica("western digital")).isEqualTo("wd");
        assertThat(NameBrands.canonica("kingston")).isEqualTo("kingston");
    }

    @Test
    void vocabularioHoldsSingleAndMultiWordBrands() {
        assertThat(NameBrands.vocabulario()).contains("kingston", "be quiet", "western digital");
    }
}

package ar.scraper.aggregator.normalize;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category")
@Story("Subcategory")
@DisplayName("SubcategoryResolver — 3-tier activity/sport subcategory resolution")
class SubcategoryResolverTest {

    private final SubcategoryResolver resolver = new SubcategoryResolver();

    @Test
    void resolverSubCategoriaTier1GorroWithNatacionKeywordReturnsNoSub() {
        Allure.parameter("nombre", "Gorro de Natación Speedo");
        Allure.parameter("categoria", "Gorro");
        assertThat(resolver.resolver("Gorro de Natación Speedo", "Gorro")).isEmpty();
    }

    @Test
    void resolverSubCategoriaTier1GorroWithNoKeywordReturnsInvierno() {
        Allure.parameter("nombre", "Gorro de Lana Azul");
        Allure.parameter("categoria", "Gorro");
        assertThat(resolver.resolver("Gorro de Lana Azul", "Gorro"))
                .isEqualTo("invierno");
    }

    @Test
    void resolverSubCategoriaTier1MallaWithBikiniKeywordReturnsBikini() {
        Allure.parameter("nombre", "Malla Bikini Triangular");
        Allure.parameter("categoria", "Malla");
        assertThat(resolver.resolver("Malla Bikini Triangular", "Malla"))
                .isEqualTo("bikini");
    }

    @Test
    void resolverSubCategoriaTier2MediasWithHockeyReturnsNoSub() {
        Allure.parameter("nombre", "Medias de Hockey Senior");
        Allure.parameter("categoria", "Medias");
        assertThat(resolver.resolver("Medias de Hockey Senior", "Medias")).isEmpty();
    }

    @Test
    void resolverSubCategoriaTier2PadelOnApparelReturnsNoSub() {
        Allure.parameter("nombre", "Remera Padel Club");
        Allure.parameter("categoria", "Remera");
        assertThat(resolver.resolver("Remera Padel Club", "Remera")).isEmpty();
    }

    @Test
    void resolverSubCategoriaTier2BasquetHandballAndGolf() {
        assertThat(resolver.resolver("Zapatillas Topper Basquet Mujer", "Zapatilla")).isEmpty();
        assertThat(resolver.resolver("Pelota Handball N2", "Pelota")).isEqualTo("handball");
        assertThat(resolver.resolver("Zapatillas Handball Mujer", "Zapatilla")).isEmpty();
        assertThat(resolver.resolver("Zapatillas Golf Hombre", "Zapatilla")).isEmpty();
        assertThat(resolver.resolver("Guante de Golf", "Guantes")).isEmpty();
        assertThat(resolver.resolver("Zapatillas Basquetbol", "Zapatilla")).isEqualTo("");
    }

    @Test
    void resolverSubCategoriaWordBoundaryGuardPreventsEmbeddedMatch() {
        Allure.parameter("nombre", "Raqueta espadela especial");
        Allure.parameter("categoria", "Accesorio Deportivo");
        assertThat(resolver.resolver("Raqueta espadela especial", "Accesorio Deportivo"))
                .isEqualTo("");
    }

    @Test
    void resolverSubCategoriaRunningSkippedWhenCategoriaContainsRunning() {
        Allure.parameter("nombre", "Zapatilla Running Adidas");
        Allure.parameter("categoria", "Zapatilla Running");
        assertThat(resolver.resolver("Zapatilla Running Adidas", "Zapatilla Running"))
                .isEqualTo("");
    }

    @Test
    void resolverSubCategoriaTier3DefaultReturnsEmpty() {
        Allure.parameter("nombre", "Buzo Invierno Premium");
        Allure.parameter("categoria", "Buzo");
        assertThat(resolver.resolver("Buzo Invierno Premium", "Buzo"))
                .isEqualTo("");
    }

    @Test
    @DisplayName("Botas + snowboarding keyword gets no sport sub: the sport lives in deporte")
    void resolverSubCategoriaBotasSnowboarding() {
        Allure.parameter("nombre", "Botas Snowboarding Nike");
        Allure.parameter("categoria", "Botas");
        assertThat(resolver.resolver("Botas Snowboarding Nike", "Botas")).isEmpty();
    }
}

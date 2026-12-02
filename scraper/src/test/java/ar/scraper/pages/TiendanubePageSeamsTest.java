package ar.scraper.pages;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping Engine")
@Feature("TiendaNube Parsing")
@Story("Catalogue seams")
@DisplayName("TiendanubePage — catalogue seams")
class TiendanubePageSeamsTest {

    private TiendanubePage base() {
        return new TiendanubePage(null, 0, "x", "https://x.com/productos/", 0, 1);
    }

    @Test
    @DisplayName("por defecto el catalogo es la baseUrl y nada mas")
    void baseCatalogueIsJustTheBaseUrl() {
        assertThat(base().catalogoUrls()).containsExactly("https://x.com/productos/");
    }

    @Test
    @DisplayName("por defecto se intenta la API — el camino rapido sigue siendo el default")
    void baseTriesTheApi() {
        assertThat(base().usaApi()).isTrue();
    }

    @Test
    @DisplayName("Monkyforce no cambia ninguno de los dos: solo especializa el nombre")
    void monkyforceLeavesBothSeamsAlone() {
        MonkyforcePage mf = new MonkyforcePage(null, 0, "Monkyforce",
                "https://www.monkyforce.com/productos/", 0, 1, List.of());
        assertThat(mf.catalogoUrls()).containsExactly("https://www.monkyforce.com/productos/");
        assertThat(mf.usaApi()).isTrue();
    }
}

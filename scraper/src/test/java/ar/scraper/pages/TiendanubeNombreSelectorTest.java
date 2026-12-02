package ar.scraper.pages;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping Engine")
@Feature("TiendaNube Parsing")
@Story("Nombre selector")
@DisplayName("TiendanubePage — product name selector resolution")
class TiendanubeNombreSelectorTest {

    @Test
    void baseUsaHeadingsGenericos() {
        TiendanubePage base = new TiendanubePage(null, 0, "x", "https://x.com", 0, 1);
        assertThat(base.nombreSelectorJs()).contains("h1,h2,h3,h4");
    }

    @Test
    void monkyforcePriorizaItemNameYNoUsaH4() {
        MonkyforcePage mf = new MonkyforcePage(null, 0, "Monkyforce",
                "https://www.monkyforce.com/productos/", 0, 1, java.util.List.of());
        assertThat(mf.nombreSelectorJs()).contains("js-item-name");
        assertThat(mf.nombreSelectorJs()).doesNotContain("h4");
    }
}

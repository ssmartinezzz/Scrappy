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
@Story("Pagination cap")
@DisplayName("TiendanubePage — page cap wiring")
class TiendanubePageMaxPaginasTest {

    @Test
    @DisplayName("el default publico es 60, la unica definicion del numero")
    void defaultIsSixty() {
        assertThat(TiendanubePage.MAX_PAGINAS_DEFAULT).isEqualTo(60);
    }

    @Test
    @DisplayName("el constructor de 6 args sigue compilando y significa el default")
    void sixArgConstructorKeepsMeaningTheDefault() {
        TiendanubePage p = new TiendanubePage(null, 0, "x", "https://x.com", 0, 1);
        assertThat(p.maxPaginas()).isEqualTo(TiendanubePage.MAX_PAGINAS_DEFAULT);
    }

    @Test
    @DisplayName("el constructor de 7 args sigue compilando y significa el default")
    void sevenArgConstructorKeepsMeaningTheDefault() {
        TiendanubePage p = new TiendanubePage(null, 0, "x", "https://x.com", 0, 1, List.of());
        assertThat(p.maxPaginas()).isEqualTo(TiendanubePage.MAX_PAGINAS_DEFAULT);
    }

    @Test
    @DisplayName("el constructor explicito transporta el cap hasta la pagina")
    void explicitCapReachesThePage() {
        TiendanubePage p = new TiendanubePage(null, 0, "x", "https://x.com", 0, 1, List.of(), 120);
        assertThat(p.maxPaginas()).isEqualTo(120);
    }

    @Test
    @DisplayName("una subclase hereda el cap sin re-implementar nada")
    void subclassInheritsTheCap() {
        MonkyforcePage mf = new MonkyforcePage(null, 0, "Monkyforce",
                "https://www.monkyforce.com/productos/", 0, 1, List.of(), 45);
        assertThat(mf.maxPaginas()).isEqualTo(45);
    }
}

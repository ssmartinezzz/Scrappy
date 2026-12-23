package ar.scraper.outfits;

import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplements / Style")
@Story("Supplement value ranking")
@DisplayName("SupplementCombo — preferred brands compete on price per gram")
class SupplementComboMarcaPreferidaTest {

    private OutfitService outfitService;

    private static final Set<String> PROTEINA = Set.of("Proteína en Polvo");

    @BeforeEach
    void setUp() {
        outfitService = new OutfitService(new RecommendationService());
    }

    @Test
    @DisplayName("Any preferred brand can win — the cheapest per gram does")
    void entreMarcasPreferidasGanaElMejorPrecioPorGramo() {
        var ena   = suplemento("Whey ENA 1kg", 20000, "ENA");
        var star  = suplemento("Whey Star 1kg", 12000, "Star Nutrition");
        var gold  = suplemento("Whey Gold 1kg", 30000, "Gold Nutrition");

        assertThat(pick(List.of(ena, star, gold)).marca()).isEqualTo("Star Nutrition");
    }

    @Test
    @DisplayName("...and the same pool with a cheaper ENA flips to ENA")
    void elMismoPoolConEnaMasBarataEligeEna() {
        var ena   = suplemento("Whey ENA 2kg", 16000, "ENA");
        var star  = suplemento("Whey Star 1kg", 12000, "Star Nutrition");
        var gold  = suplemento("Whey Gold 1kg", 30000, "Gold Nutrition");

        assertThat(pick(List.of(ena, star, gold)).marca()).isEqualTo("ENA");
    }

    @Test
    @DisplayName("Integralmedica weighs as much as BSN: it beats a cheaper ENA and $/g decides between both")
    void integralmedicaPesaLoMismoQueBsn() {
        var ena      = suplemento("Whey ENA 1kg", 10000, "ENA");
        var bsn      = suplemento("BSN Whey 1kg", 60000, "BSN");
        var integral = suplemento("INTEGRALMEDICA Whey 100% Pure 900 gr", 45000, "Integralmedica");

        assertThat(pick(List.of(ena, integral)).marca()).isEqualTo("Integralmedica");
        assertThat(pick(List.of(ena, bsn, integral)).marca()).isEqualTo("Integralmedica");

        var bsnBarata = suplemento("BSN Whey 1kg", 30000, "BSN");
        assertThat(pick(List.of(ena, bsnBarata, integral)).marca()).isEqualTo("BSN");
    }

    @Test
    @DisplayName("A preferred brand still beats an unlisted one, however cheap")
    void laMarcaPreferidaSigueGanandoleALaDesconocida() {
        var generica = suplemento("Whey Generica 5kg", 10000, "");
        var ena      = suplemento("Whey ENA 1kg", 20000, "ENA");

        assertThat(pick(List.of(generica, ena)).marca()).isEqualTo("ENA");
    }

    @Test
    @DisplayName("Syntha-6 is a product LINE, not a brand: Product.marca() says BSN")
    void syntha6EsPreferidaAunqueLaMarcaSeaBsn() {
        var generica = suplemento("Whey Generica 5kg", 10000, "");
        var syntha   = suplemento("BSN Syntha-6 Clasico Proteína 658g", 20000, "BSN");

        assertThat(pick(List.of(generica, syntha)).nombre())
                .isEqualTo("BSN Syntha-6 Clasico Proteína 658g");
    }

    @Test
    @DisplayName("Syntha-6 written with a space normalizes to the same token")
    void syntha6ConEspacioTambienMatchea() {
        var generica = suplemento("Whey Generica 5kg", 10000, "");
        var syntha   = suplemento("BSN Syntha 6 ISOLATE 907g", 20000, "");

        assertThat(pick(List.of(generica, syntha)).nombre()).isEqualTo("BSN Syntha 6 ISOLATE 907g");
    }

    @Test
    @DisplayName("BSN outranks the rest of the set: in stock, it wins regardless of $/g")
    void bsnGanaSiempreQueHayaStock() {
        var syntha = suplemento("BSN Syntha-6 907g", 30000, "BSN");
        var star   = suplemento("Whey Star 907g", 12000, "Star Nutrition");

        assertThat(pick(List.of(syntha, star)).marca()).isEqualTo("BSN");
    }

    @Test
    @DisplayName("Between two BSN products, price per gram still decides")
    void entreDosBsnDecideElPrecioPorGramo() {
        var chico  = suplemento("BSN Syntha-6 658g", 25000, "BSN");
        var grande = suplemento("BSN Syntha-6 Isolate 907g", 30000, "BSN");

        assertThat(pick(List.of(chico, grande)).nombre()).isEqualTo("BSN Syntha-6 Isolate 907g");
    }

    @Test
    @DisplayName("Without BSN in the pool, the other preferred brands compete on $/g as before")
    void sinBsnLasDemasCompitenPorPrecio() {
        var ena  = suplemento("Whey ENA 1kg", 20000, "ENA");
        var star = suplemento("Whey Star 1kg", 12000, "Star Nutrition");

        assertThat(pick(List.of(ena, star)).marca()).isEqualTo("Star Nutrition");
    }

    @Test
    @DisplayName("BSA is gone: it matched zero catalog rows and was a typo for Syntha-6")
    void bsaYaNoEsMarcaPreferida() {
        var bsa      = suplemento("Whey BSA 1kg", 20000, "BSA");
        var generica = suplemento("Whey Generica 2kg", 10000, "");

        assertThat(pick(List.of(bsa, generica)).nombre()).isEqualTo("Whey Generica 2kg");
    }

    private OutfitService.SupplementPick pick(List<Product> catalogo) {
        List<OutfitService.SupplementPick> combo =
                outfitService.armarComboSuplementos(catalogo, 0, PROTEINA);
        assertThat(combo).hasSize(1);
        return combo.get(0);
    }

    private Product suplemento(String nombre, double precio, String marca) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("Sitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test.com/" + nombre.replace(" ", "-"))
                .imagenUrl("img.jpg")
                .categoria("Proteína")
                .genero("")
                .talles(List.of())
                .ml(new Product.MlScore(50, "", false, "estable", 50))
                .marca(marca)
                .build());
    }
}

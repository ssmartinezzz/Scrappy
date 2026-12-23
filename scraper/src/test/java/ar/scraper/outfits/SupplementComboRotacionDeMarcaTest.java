package ar.scraper.outfits;

import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplement combo")
@Story("Regenerate")
@DisplayName("SupplementCombo — regenerating rotates brands, not just URLs")
class SupplementComboRotacionDeMarcaTest {

    private final SupplementCombo combo = new SupplementCombo(new RecommendationService());

    private static Product whey(String marca, String nombre, double precio) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("entreno")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/x.jpg")
                .categoria("Proteína")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("suplementos")
                .gymrat(false)
                .build());
    }

    private static Product creatina(String marca, String nombre, double precio) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("entreno")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/x.jpg")
                .categoria("Creatina")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("suplementos")
                .gymrat(false)
                .build());
    }

    private final List<Product> proteinas = List.of(
            whey("BSN", "BSN Syntha-6 907g", 60000),
            whey("BSN", "BSN Syntha-6 Isolate 907g", 70000),
            whey("BSN", "BSN Syntha-6 2270g", 140000),
            whey("ENA", "Whey ENA 1kg", 30000),
            whey("Star Nutrition", "Whey Star 1kg", 20000),
            whey("Gold Nutrition", "Whey Gold 1kg", 25000));

    private List<String> marcasEnSecuencia(List<Product> catalogo, String tipo, int clicks) {
        List<String> vistas = new ArrayList<>();
        List<String> marcas = new ArrayList<>();
        for (int i = 0; i < clicks; i++) {
            OutfitService.SupplementPick pick = combo.armarComboSuplementos(
                    catalogo, 0, Set.of(tipo), Set.copyOf(vistas)).get(0);
            vistas.add(pick.url());
            marcas.add(pick.marca());
        }
        return marcas;
    }

    @Test
    @DisplayName("the first pick is still BSN")
    void elPrimerPickSigueSiendoBsn() {
        assertThat(marcasEnSecuencia(proteinas, "Proteína en Polvo", 1)).containsExactly("BSN");
    }

    @Test
    @DisplayName("after BSN, the unseen brands follow in $/g order, not another BSN")
    void despuesDeBsnSiguenLasOtrasMarcasPorPrecioPorGramo() {
        assertThat(marcasEnSecuencia(proteinas, "Proteína en Polvo", 4))
                .containsExactly("BSN", "Star Nutrition", "Gold Nutrition", "ENA");
    }

    @Test
    @DisplayName("once every brand was shown, the cycle restarts at BSN with a new product")
    void alAgotarLasMarcasVuelveABsnConOtroProducto() {
        List<String> vistas = new ArrayList<>();
        List<OutfitService.SupplementPick> picks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            OutfitService.SupplementPick pick = combo.armarComboSuplementos(
                    proteinas, 0, Set.of("Proteína en Polvo"), Set.copyOf(vistas)).get(0);
            vistas.add(pick.url());
            picks.add(pick);
        }

        assertThat(picks.get(4).marca()).isEqualTo("BSN");
        assertThat(picks.get(4).url()).isNotEqualTo(picks.get(0).url());
    }

    @Test
    @DisplayName("creatine rotates the same way")
    void laCreatinaRotaIgual() {
        List<Product> creatinas = List.of(
                creatina("BSN", "BSN Creatine 309g", 40000),
                creatina("BSN", "BSN Creatine 600g", 70000),
                creatina("ENA", "Creatina ENA 300g", 15000),
                creatina("Star Nutrition", "Creatina Star 300g", 18000),
                creatina("Gold Nutrition", "Creatina Gold 300g", 21000));

        assertThat(marcasEnSecuencia(creatinas, "Creatina", 4))
                .containsExactly("BSN", "ENA", "Star Nutrition", "Gold Nutrition");
    }

    @Test
    @DisplayName("a brand missing from the catalog is skipped, not waited for")
    void unaMarcaSinStockSeSaltea() {
        List<Product> sinGold = proteinas.stream()
                .filter(p -> !"Gold Nutrition".equals(p.marca()))
                .collect(Collectors.toList());

        assertThat(marcasEnSecuencia(sinGold, "Proteína en Polvo", 4))
                .containsExactly("BSN", "Star Nutrition", "ENA", "BSN");
    }

    private final List<Product> creatinasConDosPrioritarias = List.of(
            creatina("BSN", "BSN Creatine 309g", 53192),
            creatina("Integralmedica", "INTEGRALMEDICA Creatina 300 gr", 35990),
            creatina("ENA", "Creatina ENA 300g", 15000),
            creatina("Star Nutrition", "Creatina Star 300g", 18000));

    @Test
    @DisplayName("BSN and Integralmedica share the top tier: $/g orders them, then the rest follows")
    void lasDosPrioritariasVanPrimeroPorPrecioPorGramo() {
        assertThat(marcasEnSecuencia(creatinasConDosPrioritarias, "Creatina", 4))
                .containsExactly("Integralmedica", "BSN", "ENA", "Star Nutrition");
    }

    @Test
    @DisplayName("a cheaper BSN goes before Integralmedica")
    void siBsnEsMasBarataPorGramoVaPrimero() {
        List<Product> creatinas = List.of(
                creatina("BSN", "BSN Creatine 300g", 20000),
                creatina("Integralmedica", "INTEGRALMEDICA Creatina 300 gr", 35990),
                creatina("ENA", "Creatina ENA 300g", 15000));

        assertThat(marcasEnSecuencia(creatinas, "Creatina", 3))
                .containsExactly("BSN", "Integralmedica", "ENA");
    }

    @Test
    @DisplayName("a Syntha-6 without brand counts as BSN, never as Integralmedica")
    void unaSynthaSinMarcaCuentaComoBsn() {
        List<Product> catalogo = List.of(
                whey("", "Proteína Syntha-6 Edge 1kg", 50000),
                whey("BSN", "BSN Syntha-6 907g", 60000),
                whey("Integralmedica", "INTEGRALMEDICA Whey 100% Pure 900 gr", 79950));

        assertThat(marcasEnSecuencia(catalogo, "Proteína en Polvo", 3))
                .containsExactly("", "Integralmedica", "BSN");
    }
}

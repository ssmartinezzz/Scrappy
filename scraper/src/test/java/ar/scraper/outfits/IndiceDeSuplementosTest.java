package ar.scraper.outfits;

import ar.scraper.atributos.SuplementosConAtributos;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Supplement combo")
@Story("Catalog index")
@DisplayName("SupplementCombo — supplements are indexed once per catalog snapshot")
class IndiceDeSuplementosTest {

    private static final String CREATINA = "Creatina";

    private final SupplementCombo combo = new SupplementCombo(new RecommendationService());

    private static Product producto(String nombre, String categoria, String rubro, double precio) {
        return SuplementosConAtributos.de(Product.builder()
                .sitio("entreno")
                .nombre(nombre)
                .precio(precio)
                .url("https://test/" + nombre.replace(' ', '-'))
                .imagenUrl("https://img/x.jpg")
                .categoria(categoria)
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("ENA")
                .rubro(rubro)
                .build());
    }

    private static Product creatina(String nombre, double precio) {
        return producto(nombre, CREATINA, "suplementos", precio);
    }

    private String elegida(List<Product> catalogo) {
        var picks = combo.armarComboSuplementos(catalogo, 0, Set.of(CREATINA), Set.of());
        return picks.isEmpty() ? null : picks.get(0).nombre();
    }

    @Test
    @DisplayName("the same snapshot is walked once, however many combos are built")
    void recorreElCatalogoUnaSolaVez() {
        var catalogo = new CatalogoContado(List.of(creatina("Creatina A 300g", 20000), creatina("Creatina B 300g", 10000)));

        elegida(catalogo);
        int lecturas = catalogo.lecturas;
        String segunda = elegida(catalogo);
        combo.armarComboSuplementos(catalogo, 15000, Set.of(CREATINA, "BCAA"), Set.of());

        assertThat(lecturas).isPositive();
        assertThat(catalogo.lecturas).isEqualTo(lecturas);
        assertThat(segunda).isEqualTo("Creatina B 300g");
    }

    @Test
    @DisplayName("a new snapshot replaces the index, even with the same size")
    void otroSnapshotReindexa() {
        elegida(List.of(creatina("Creatina Vieja 300g", 10000)));

        assertThat(elegida(List.of(creatina("Creatina Nueva 300g", 10000)))).isEqualTo("Creatina Nueva 300g");
        assertThat(elegida(List.of())).isNull();
    }

    @Test
    @DisplayName("alternating between two snapshots never mixes their products")
    void alternarSnapshotsNoLosMezcla() {
        List<Product> a = List.of(creatina("Creatina A 300g", 10000));
        List<Product> b = List.of(creatina("Creatina B 300g", 10000));

        assertThat(List.of(elegida(a), elegida(b), elegida(a)))
                .containsExactly("Creatina A 300g", "Creatina B 300g", "Creatina A 300g");
    }

    @Test
    @DisplayName("a list that grew is indexed again")
    void unaListaQueCrecioSeReindexa() {
        List<Product> catalogo = new ArrayList<>(List.of(creatina("Creatina A 300g", 20000)));
        elegida(catalogo);

        catalogo.add(creatina("Creatina B 300g", 10000));

        assertThat(elegida(catalogo)).isEqualTo("Creatina B 300g");
    }

    @Test
    @DisplayName("products outside the supplement family never reach the index")
    void loAjenoNoEntra() {
        Product ajeno = creatina("Creatina A 300g", 10000).toBuilder().categoria("Remera").rubro("indumentaria").build();

        assertThat(elegida(List.of(ajeno))).isNull();
    }

    private static final class CatalogoContado extends AbstractList<Product> {
        private final List<Product> productos;
        private int lecturas;

        private CatalogoContado(List<Product> productos) {
            this.productos = productos;
        }

        @Override
        public Product get(int i) {
            lecturas++;
            return productos.get(i);
        }

        @Override
        public int size() {
            return productos.size();
        }
    }
}

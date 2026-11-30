package ar.scraper.aggregator.grouping;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static ar.scraper.aggregator.grouping.GroupingTestFixtures.product;
import static org.assertj.core.api.Assertions.assertThat;

@Epic("Aggregation & Grouping")
@Feature("Grouping")
@Story("Product group summary")
@DisplayName("ProductGroup — summary of one matched group")
class ProductGroupTest {

    private static Product withImage(Product p, String img) {
        return Product.builder().sitio(p.sitio()).nombre(p.nombre()).precio(p.precio())
                .url(p.url()).imagenUrl(img).categoria(p.categoria()).genero("")
                .talles(List.of()).ml(Product.MlScore.EMPTY).marca("").build();
    }

    @Test
    void anEmptyGroupHasNoNameCategoryImageOrSavings() {
        ProductGroup g = new ProductGroup(List.of());

        assertThat(g.getNombre()).isEmpty();
        assertThat(g.getCategoria()).isEmpty();
        assertThat(g.getImg()).isEmpty();
        assertThat(g.size()).isZero();
        assertThat(g.precioMinimo()).isZero();
        assertThat(g.precioMaximo()).isZero();
        assertThat(g.ahorroPct()).isZero();
    }

    @Test
    void productsAreSortedByPriceAndTheCheapestSetsTheCategory() {
        ProductGroup g = new ProductGroup(List.of(
                product("B", "Air Max 90", "Nike", "Zapatilla Urbana", 200),
                product("A", "Air Max 90", "Nike", "Zapatilla", 100)));

        assertThat(g.getProductos()).extracting(Product::sitio).containsExactly("A", "B");
        assertThat(g.getCategoria()).isEqualTo("Zapatilla");
        assertThat(g.sitiosDistintos()).isEqualTo(2);
        assertThat(g.precioMinimo()).isEqualTo(100);
        assertThat(g.precioMaximo()).isEqualTo(200);
        assertThat(g.ahorroPct()).isEqualTo(50.0);
    }

    @Test
    void aNullCategoryOnTheCheapestProductReadsAsBlank() {
        ProductGroup g = new ProductGroup(List.of(product("A", "Air Max 90", "Nike", null, 100)));

        assertThat(g.getCategoria()).isEmpty();
    }

    @Test
    void theNameIsTheShortestOne() {
        ProductGroup g = new ProductGroup(List.of(
                product("A", "Zapatilla Nike Air Max 90 Essential", "Nike", "Zapatilla", 100),
                product("B", "Nike Air Max 90", "Nike", "Zapatilla", 120),
                product("C", "Zapatilla Nike Air Max 90", "Nike", "Zapatilla", 140)));

        assertThat(g.getNombre()).isEqualTo("Nike Air Max 90");
    }

    @Test
    void theImageIsTheFirstNonBlankOneInPriceOrder() {
        Product cheapNoImage = withImage(product("A", "Air Max 90", "Nike", "Zapatilla", 100), " ");
        Product midImage = withImage(product("B", "Air Max 90", "Nike", "Zapatilla", 120), "https://img/b.jpg");
        Product dearImage = withImage(product("C", "Air Max 90", "Nike", "Zapatilla", 140), "https://img/c.jpg");

        assertThat(new ProductGroup(List.of(dearImage, cheapNoImage, midImage)).getImg()).isEqualTo("https://img/b.jpg");
    }

    @Test
    void savingsAreZeroWhenEverythingIsFree() {
        ProductGroup g = new ProductGroup(List.of(
                product("A", "Muestra", "", "Otros", 0), product("B", "Muestra", "", "Otros", 0)));

        assertThat(g.ahorroPct()).isZero();
    }
}

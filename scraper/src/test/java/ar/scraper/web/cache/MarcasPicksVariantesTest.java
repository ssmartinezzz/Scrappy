package ar.scraper.web.cache;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.model.Product;
import ar.scraper.web.dto.MarcasPicksDtos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class MarcasPicksVariantesTest {

    private static Product p(String id, String nombre, double precio, String categoria, String rubro) {
        return Product.builder()
                .sitio("Easy").nombre(nombre).precio(precio)
                .url("https://s/" + id).imagenUrl("img").categoria(categoria).genero("")
                .talles(List.of()).ml(Product.MlScore.EMPTY).marca("Mosconi").rubro(rubro)
                .marcaPremium(false).senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1).subCategoria("")
                .visual(Product.VisualAttrs.EMPTY).build();
    }

    private static AggregatedResult catalogo(Product... ps) {
        return new AggregatedResult(List.of(ps), Map.of(), Map.of(), null, 0, 0);
    }

    private static List<String> urls(List<MarcasPicksDtos.MejoresCategoria> cards, String categoria) {
        return cards.stream().filter(c -> categoria.equals(c.getCategoria()))
                .flatMap(c -> c.getPicks().stream()).map(MarcasPicksDtos.Pick::getUrl).sorted().toList();
    }

    @Test
    void colourAndFinishVariantsCollapseButCountAndPagesKeepThem() {
        var ca = catalogo(
                p("a", "Mesa de Luz Dakar 1 Cajón Nebraska Natural", 100, "Mesa de Luz", "hogar"),
                p("b", "Mesa de Luz Dakar 1 Cajón Gris", 100, "Mesa de Luz", "hogar"),
                p("c", "Mesa de Luz Dakar 1 Cajón Venezia", 100, "Mesa de Luz", "hogar"));

        var cards = MarcasPicksView.mejores(ca, "", false);
        assertThat(urls(cards, "Mesa de Luz")).hasSize(1);
        assertThat(cards.getFirst().getCount()).isEqualTo(3);
        assertThat(MarcasPicksView.ranking(ca, "", false, "").get("Mesa de Luz")).hasSize(3);
    }

    @Test
    void sizesAndMeasuresStayApart() {
        var ca = catalogo(
                p("a", "Freezer Horizontal 200 L", 100, "Freezer", "electrodomesticos"),
                p("b", "Freezer Horizontal 300 L", 100, "Freezer", "electrodomesticos"),
                p("c", "Rack TV 90 cm", 100, "Freezer", "electrodomesticos"),
                p("d", "Rack TV 120 cm", 100, "Freezer", "electrodomesticos"),
                p("e", "Neumático 175/65 R14", 100, "Freezer", "electrodomesticos"),
                p("f", "Neumático 175/70 R14", 100, "Freezer", "electrodomesticos"));

        assertThat(urls(MarcasPicksView.mejores(ca, "", false), "Freezer")).hasSize(6);
    }

    @Test
    void trailingCodesMergeOnlyAtTheSamePrice() {
        var ca = catalogo(
                p("a", "Bajo Mesada Orlandi 4054", 100, "Mueble de Cocina", "hogar"),
                p("b", "Bajo Mesada Orlandi 4055", 100, "Mueble de Cocina", "hogar"),
                p("c", "Bajo Mesada Orlandi 4056", 150, "Mueble de Cocina", "hogar"));

        assertThat(urls(MarcasPicksView.mejores(ca, "", false), "Mueble de Cocina"))
                .containsExactly("https://s/a", "https://s/c");
    }

    @Test
    void otherRubrosKeepEveryVariant() {
        var ca = catalogo(
                p("a", "Remera Lisa Negra", 100, "Remera", "indumentaria"),
                p("b", "Remera Lisa Blanca", 100, "Remera", "indumentaria"));

        assertThat(urls(MarcasPicksView.mejores(ca, "", false), "Remera")).hasSize(2);
    }

    @Test
    void variantsAreNotReplacedByOtherVariantsWhenTheListIsFull() {
        var productos = IntStream.range(0, 30)
                .mapToObj(i -> p("v" + i, "Placard Uno " + (i % 2 == 0 ? "Gris" : "Blanco"), 100, "Placard", "hogar"))
                .toArray(Product[]::new);

        assertThat(urls(MarcasPicksView.mejores(catalogo(productos), "", false), "Placard")).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"hogar", "construccion", "electrodomesticos"})
    void otrosIsHiddenFromCardsAndPagesInTheHomeRubros(String rubro) {
        var ca = catalogo(p("a", "Cosa Rara", 100, "Otros", rubro));

        assertThat(MarcasPicksView.mejores(ca, "", false)).isEmpty();
        assertThat(MarcasPicksView.ranking(ca, "", false, "")).isEmpty();
    }

    @Test
    void otrosStaysInOtherRubros() {
        var ca = catalogo(p("a", "Cosa Rara", 100, "Otros", "indumentaria"));

        assertThat(urls(MarcasPicksView.mejores(ca, "", false), "Otros")).containsExactly("https://s/a");
    }
}

package ar.scraper.model;

import ar.scraper.model.atributos.SinAtributos;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProductAtributosTest {

    private static Product.ProductBuilder base() {
        return Product.builder().sitio("tienda").nombre("Producto").precio(10.0).url("u");
    }

    @Test
    void elBuilderDejaSinAtributosPorDefecto() {
        assertThat(base().build().atributos()).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    void nullSeConvierteEnSinAtributos() {
        assertThat(base().atributos(null).build().atributos()).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    void toBuilderConservaLosAtributos() {
        Product p = base().build();
        assertThat(p.toBuilder().build().atributos()).isEqualTo(p.atributos());
    }

    @Test
    void cadaConstructorSobrecargadoDejaSinAtributos() {
        Instant t = Instant.EPOCH;
        Product c21 = new Product("s", "n", 1, null, "u", "", "c", "g", List.of(), Product.MlScore.EMPTY,
                "", "indumentaria", false, false, Product.SenalCompra.EMPTY, Product.SenalFinanciacion.EMPTY,
                1, "", "", Product.VisualAttrs.EMPTY, null);
        Product c24 = new Product("s", "n", 1, null, "u", "", "c", "g", List.of(), Product.MlScore.EMPTY,
                "", "indumentaria", false, false, Product.SenalCompra.EMPTY, Product.SenalFinanciacion.EMPTY,
                1, "", "", Product.VisualAttrs.EMPTY, null, true, t, t);
        Product c25 = new Product("s", "n", 1, null, "u", "", "c", "g", List.of(), Product.MlScore.EMPTY,
                "", "indumentaria", false, false, Product.SenalCompra.EMPTY, Product.SenalFinanciacion.EMPTY,
                1, "", "", Product.VisualAttrs.EMPTY, null, true, t, t, List.of());
        Product c26 = new Product("s", "n", 1, null, "u", "", "c", "g", List.of(), Product.MlScore.EMPTY,
                "", "indumentaria", false, false, Product.SenalCompra.EMPTY, Product.SenalFinanciacion.EMPTY,
                1, "", "", Product.VisualAttrs.EMPTY, null, true, t, t, List.of(), true);
        assertThat(List.of(c21, c24, c25, c26))
                .allSatisfy(p -> assertThat(p.atributos()).isSameAs(SinAtributos.INSTANCIA));
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.SinAtributos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RasgosDeAtributosTest {

    private static final Product P =
            Product.builder().sitio("tienda").nombre("Producto").precio(1).url("u").build();

    @Test
    void sinAtributosNoEmiteNada() {
        List<String> rasgos = new ArrayList<>();
        new RasgosDeAtributos().agregar(P, rasgos::add);
        assertThat(rasgos).isEmpty();
    }

    @Test
    void delegaEnElExtractorRegistradoParaLaFamilia() {
        List<String> rasgos = new ArrayList<>();
        RasgosDeAtributos puente = new RasgosDeAtributos(
                Map.of(SinAtributos.class, (p, salida) -> salida.accept("a:x")));
        puente.agregar(P, rasgos::add);
        assertThat(rasgos).containsExactly("a:x");
    }

    @Test
    void elIndicePorDefectoNoCambiaSusTokens() {
        List<Product> productos = List.of(P);
        TextSimilarityIndex conPuente = new TextSimilarityIndex(productos);
        TextSimilarityIndex sinPuente = new TextSimilarityIndex(productos,
                List.of(new RasgosBase(), new RasgosCapacidad()));
        assertThat(conPuente.vectorDe(P.url())).isEqualTo(sinPuente.vectorDe(P.url())).isNotEmpty();
    }
}

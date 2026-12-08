package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.SinAtributos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistroDeExtractoresDeAtributosTest {

    private static final Atributos MARCADOR = new SinAtributos();

    private static Product de(String categoria) {
        return Product.builder().sitio("tienda").nombre("Producto").precio(1).url("u")
                .categoria(categoria).build();
    }

    private static ExtractorDeAtributos extractor(String... categorias) {
        return new ExtractorDeAtributos() {
            @Override public Set<String> categorias() { return Set.of(categorias); }
            @Override public Atributos extraer(Product p) { return MARCADOR; }
        };
    }

    @Test
    void sinExtractoresDevuelveSinAtributos() {
        assertThat(RegistroDeExtractoresDeAtributos.porDefecto().extraer(de("Zapatilla")))
                .isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    void categoriaVaciaONulaDevuelveSinAtributos() {
        RegistroDeExtractoresDeAtributos r = new RegistroDeExtractoresDeAtributos(List.of(extractor("Cooler")));
        assertThat(r.extraer(de(""))).isSameAs(SinAtributos.INSTANCIA);
        assertThat(r.extraer(de(null))).isSameAs(SinAtributos.INSTANCIA);
        assertThat(r.extraer(de("Otra"))).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    void resuelveLaCategoriaCanonicaExacta() {
        RegistroDeExtractoresDeAtributos r =
                new RegistroDeExtractoresDeAtributos(List.of(extractor("Fuente de Alimentación")));
        assertThat(r.extraer(de("Fuente de Alimentación"))).isSameAs(MARCADOR);
        assertThat(r.extraer(de(" Fuente de Alimentación "))).isSameAs(MARCADOR);
        assertThat(r.extraer(de("fuente de alimentacion"))).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    void rechazaCategoriaDuplicada() {
        assertThatThrownBy(() -> new RegistroDeExtractoresDeAtributos(
                List.of(extractor("Cooler"), extractor("Cooler"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaCategoriaVacia() {
        assertThatThrownBy(() -> new RegistroDeExtractoresDeAtributos(List.of(extractor(" "))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

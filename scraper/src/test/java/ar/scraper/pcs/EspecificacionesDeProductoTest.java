package ar.scraper.pcs;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EspecificacionesDeProducto — benchmark scores come from the model through the table, not from the row")
class EspecificacionesDeProductoTest {

    private static Product producto(String nombre, String categoria) {
        return ProductosConAtributos.de(Product.builder().sitio("Sitio").url("https://x.test/" + nombre).nombre(nombre)
                .categoria(categoria).precio(1000).build());
    }

    @Test
    @DisplayName("a CPU gets the same scores the parser computes from its name")
    void cpuIgualAlParser() {
        String nombre = "Micro AMD Ryzen 7 9700X AM5";
        TechSpecs parseado = TechSpecsParser.parse(nombre, "CPU");

        TechSpecs leido = EspecificacionesDeProducto.de(producto(nombre, "CPU"));

        assertThat(parseado.rendimiento()).isPositive();
        assertThat(leido.rendimiento()).isEqualTo(parseado.rendimiento());
        assertThat(leido.rendimientoGaming()).isEqualTo(parseado.rendimientoGaming());
        assertThat(leido.modelo()).isEqualTo(parseado.modelo());
    }

    @Test
    @DisplayName("a GPU gets the same score the parser computes from its name")
    void gpuIgualAlParser() {
        String nombre = "Placa de Video NVIDIA GeForce RTX 5070 Ti 16GB";
        TechSpecs parseado = TechSpecsParser.parse(nombre, "GPU");

        TechSpecs leido = EspecificacionesDeProducto.de(producto(nombre, "GPU"));

        assertThat(leido.rendimiento()).isEqualTo(parseado.rendimiento());
    }

    @Test
    @DisplayName("without a model there is no score, and a non-chip family is untouched")
    void sinModeloSinPuntaje() {
        assertThat(EspecificacionesDeProducto.de(producto("Micro generico", "CPU")).rendimiento()).isZero();
        assertThat(EspecificacionesDeProducto.de(producto("Fuente Antec 750W 80 Plus Gold", "Fuente")).watts())
                .isEqualTo(750);
    }

    @Test
    @DisplayName("a product without attributes reads as empty specs")
    void sinAtributos() {
        Product p = Product.builder().sitio("Sitio").url("https://x.test/n").nombre("Remera").categoria("Remera").precio(1)
                .atributos(SinAtributos.INSTANCIA).build();

        assertThat(EspecificacionesDeProducto.de(p)).isEqualTo(TechSpecs.EMPTY);
    }
}

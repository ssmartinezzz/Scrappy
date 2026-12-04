package ar.scraper.pcs;

import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.AtributosTecnologia;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosTecnologia — TechSpecsParser wrapped into one typed record per family")
class ExtractorDeAtributosTecnologiaTest {

    private static final ExtractorDeAtributosTecnologia EXTRACTOR = new ExtractorDeAtributosTecnologia();

    private static Product producto(String nombre, String categoria) {
        return Product.builder().sitio("S").nombre(nombre).precio(1).url("https://t/" + nombre)
                .categoria(categoria).rubro("tecnologia").build();
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
            "Micro AMD Ryzen 7 9700X AM5|CPU",
            "Procesador Intel Core i5 12400F LGA1700|CPU",
            "Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5|Motherboard",
            "Motherboard Gigabyte H410M LGA1200 DDR4|Motherboard",
            "Memoria RAM Corsair Vengeance DDR5 64GB (2x32GB) 6000MHz CL30|RAM",
            "Placa de video MSI GeForce RTX 4060 8GB|GPU",
            "Fuente Antec 750W 80 Plus Bronze ATX 3.1|Fuente",
            "Gabinete Corsair 4000D Mid Tower ATX|Gabinete",
            "Cooler Cooler Master Hyper 212 AM4 AM5 LGA1700 4 heatpipes|Cooler",
            "Water Cooler Corsair H150i 360mm AM5 LGA1700|Cooler",
            "Disco SSD M.2 NVMe Kingston 1TB|Almacenamiento",
            "Mini PC Intel Core i5 16GB|Mini PC"})
    @DisplayName("the record's specs(), with the scores resolved from its model, equals what the parser returns for that name")
    void specsDelRegistroIgualanAlParser(String nombre, String categoria) {
        Product p = producto(nombre, categoria);

        Atributos atributos = EXTRACTOR.extraer(p);

        assertThat(atributos).isInstanceOf(AtributosTecnologia.class);
        assertThat(EspecificacionesDeProducto.de(p.toBuilder().atributos(atributos).build()))
                .isEqualTo(TechSpecsParser.parse(nombre, categoria));
    }

    @Test
    @DisplayName("each categoria maps to its own record type")
    void unTipoPorCategoria() {
        assertThat(EXTRACTOR.extraer(producto("Ryzen 5 5600 AM4", "CPU"))).isInstanceOf(AtributosCpu.class);
        assertThat(EXTRACTOR.extraer(producto("B550M AM4", "Motherboard"))).isInstanceOf(AtributosMotherboard.class);
        assertThat(EXTRACTOR.extraer(producto("DDR4 16GB", "RAM"))).isInstanceOf(AtributosRam.class);
        assertThat(EXTRACTOR.extraer(producto("RTX 4060", "GPU"))).isInstanceOf(AtributosGpu.class);
        assertThat(EXTRACTOR.extraer(producto("Fuente 650W", "Fuente"))).isInstanceOf(AtributosFuente.class);
        assertThat(EXTRACTOR.extraer(producto("Gabinete ATX", "Gabinete"))).isInstanceOf(AtributosGabinete.class);
        assertThat(EXTRACTOR.extraer(producto("Cooler AM4", "Cooler"))).isInstanceOf(AtributosCooler.class);
        assertThat(EXTRACTOR.extraer(producto("SSD 1TB", "Almacenamiento")))
                .isInstanceOf(AtributosAlmacenamiento.class);
        assertThat(EXTRACTOR.extraer(producto("Mini PC i5", "Mini PC"))).isInstanceOf(AtributosMiniPc.class);
    }

    @Test
    @DisplayName("a name with nothing readable still yields a typed record, all abstention")
    void nombreSinDatosEsUnRegistroVacio() {
        Atributos atributos = EXTRACTOR.extraer(producto("Producto sin datos", "Cooler"));

        assertThat(atributos).isInstanceOf(AtributosCooler.class);
        assertThat(((AtributosTecnologia) atributos).specs()).isEqualTo(TechSpecs.EMPTY);
    }

    @Test
    @DisplayName("the cooler keeps every supported socket in the record, in canonical (sorted) order")
    void coolerConservaLosSockets() {
        AtributosCooler cooler = (AtributosCooler) EXTRACTOR.extraer(
                producto("Cooler Hyper 212 AM4 AM5 LGA1700 LGA1200", "Cooler"));

        assertThat(cooler.socketsSoportados()).containsExactly("AM4", "AM5", "LGA1200", "LGA1700");
    }

    @Test
    @DisplayName("the registry built from it covers the nine categorias and leaves the rest without attributes")
    void registroCubreLasNueveCategorias() {
        RegistroDeExtractoresDeAtributos registro = new RegistroDeExtractoresDeAtributos(List.of(EXTRACTOR));

        for (String categoria : ExtractorDeAtributosTecnologia.CATEGORIAS) {
            assertThat(registro.extraer(producto("Algo", categoria))).as(categoria)
                    .isInstanceOf(AtributosTecnologia.class);
        }
        assertThat(ExtractorDeAtributosTecnologia.CATEGORIAS).hasSize(9);
        assertThat(registro.extraer(producto("Remera", "Remera"))).isSameAs(SinAtributos.INSTANCIA);
        assertThat(registro.extraer(producto("Monitor 24", "Monitor"))).isSameAs(SinAtributos.INSTANCIA);
    }
}

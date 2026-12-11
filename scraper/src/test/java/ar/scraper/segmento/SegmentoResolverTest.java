package ar.scraper.segmento;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.segmento.SegmentoResolver.Hoja;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SegmentoResolver — the /picks leaf of a product, with one definition")
class SegmentoResolverTest {

    private final SegmentoResolver resolver = SegmentoResolver.porDefecto();

    private static Product producto(String categoria, String sub, Atributos atributos) {
        return Product.builder().sitio("Sitio").nombre("Producto de prueba").url("https://segmento.test/p")
                .categoria(categoria).subCategoria(sub).atributos(atributos).build();
    }

    private Hoja hoja(String categoria, String sub, Atributos atributos) {
        return resolver.resolver(producto(categoria, sub, atributos)).orElseThrow();
    }

    @Test
    @DisplayName("a product without a category has no leaf")
    void sinCategoria() {
        assertThat(resolver.resolver(producto(null, "nvme", null))).isEmpty();
        assertThat(resolver.resolver(producto("  ", "nvme", null))).isEmpty();
    }

    @Test
    @DisplayName("a blank sub is no sub, and a non-tech category carries no capacity")
    void subEnBlancoYCategoriaSinCubetas() {
        Hoja remera = hoja("Remera", "", null);
        assertThat(remera.sub()).isNull();
        assertThat(remera.capacidad()).isNull();
        assertThat(remera.slug()).isEqualTo("remera");
        assertThat(hoja("Remera", "   ", null).sub()).isNull();
        assertThat(hoja("Remera", null, null).sub()).isNull();
    }

    @Test
    @DisplayName("the sub is the stored one, trimmed, exactly as /picks matches it")
    void subTalCualLoUsaPicks() {
        Hoja compresion = hoja("Remera", " compresión ", null);
        assertThat(compresion.sub()).isEqualTo("compresión");
        assertThat(compresion.slug()).isEqualTo("remera/compresion");
        assertThat(hoja("Remera", "General", null).sub()).isEqualTo("General");
    }

    @Test
    @DisplayName("a non-tech category with a sub keeps the sub and no capacity")
    void categoriaNoTecnologicaConSub() {
        Hoja heladera = hoja("Heladera", "Cava", null);
        assertThat(heladera.sub()).isEqualTo("Cava");
        assertThat(heladera.capacidad()).isNull();
        assertThat(heladera.etiqueta()).isEqualTo("Heladera · Cava");
    }

    @Test
    @DisplayName("Almacenamiento: 1 TB NVMe is the leaf, with the bucket's own label")
    void almacenamiento() {
        Hoja h = hoja("Almacenamiento", "nvme", new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME));
        assertThat(h.capacidad()).isEqualTo("1tb");
        assertThat(h.slug()).isEqualTo("almacenamiento/nvme/1tb");
        assertThat(h.etiqueta(sub -> "NVMe")).isEqualTo("Almacenamiento · NVMe · 1 TB");
    }

    @Test
    @DisplayName("RAM, GPU, Fuente and Cooler each resolve their own bucket")
    void restoDeLasCategoriasTecnicas() {
        assertThat(hoja("RAM", "ddr5", new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 30)).slug())
                .isEqualTo("ram/ddr5/32gb");
        assertThat(hoja("GPU", "nvidia", new AtributosGpu("NVIDIA", null, 40, 12, 60, "RTX 4070")).slug())
                .isEqualTo("gpu/nvidia/12gb");
        assertThat(hoja("Fuente", "80 plus", new AtributosFuente(750, Certificacion.GOLD)).slug())
                .isEqualTo("fuente/80-plus/850w");
        assertThat(hoja("Cooler", "líquida", new AtributosCooler(TipoCooler.LIQUIDO, 240, null, 0, List.of())).slug())
                .isEqualTo("cooler/liquida/240mm");
    }

    @Test
    @DisplayName("a tech product with no sub hangs its capacity straight from the category")
    void capacidadSinSub() {
        Hoja h = hoja("RAM", null, new AtributosRam("DDR4", 16, "DIMM", 3200, 2, 16));
        assertThat(h.sub()).isNull();
        assertThat(h.slug()).isEqualTo("ram/16gb");
        assertThat(h.etiqueta()).isEqualTo("RAM · 16 GB");
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource(value = {
            "RAM,0,",
            "RAM,5,",
            "RAM,6,8gb",
            "RAM,11,8gb",
            "RAM,12,16gb",
            "Almacenamiento,150,",
            "Almacenamiento,199,",
            "Almacenamiento,200,250gb",
            "Almacenamiento,350,",
            "Almacenamiento,601,",
            "Almacenamiento,900,1tb",
            "Almacenamiento,7000,8tb",
            "Almacenamiento,2000000,8tb",
            "Fuente,540,500w",
            "Fuente,541,650w",
            "Fuente,675,650w",
            "Fuente,676,850w",
            "Fuente,951,1000w",
            "Cooler,200,120mm",
            "Cooler,201,240mm",
            "Cooler,321,360mm"
    }, nullValues = "")
    @DisplayName("capacity values on, between and outside the bucket ranges")
    void bordesDeLasCubetas(String categoria, int valor, String esperado) {
        Atributos atributos = switch (categoria) {
            case "RAM" -> new AtributosRam("DDR4", valor, "DIMM", 3200, 1, 16);
            case "Almacenamiento" -> new AtributosAlmacenamiento(valor, TipoAlmacenamiento.SSD);
            case "Fuente" -> new AtributosFuente(valor, Certificacion.BRONZE);
            default -> new AtributosCooler(TipoCooler.LIQUIDO, valor, null, 0, List.of());
        };
        assertThat(hoja(categoria, "x", atributos).capacidad()).isEqualTo(esperado);
    }

    @Test
    @DisplayName("a tech category whose product carries no attributes resolves to the sub node")
    void sinAtributos() {
        Hoja h = hoja("Almacenamiento", "nvme", null);
        assertThat(h.capacidad()).isNull();
        assertThat(h.capacidadEtiqueta()).isNull();
        assertThat(h.slug()).isEqualTo("almacenamiento/nvme");
    }

    @Test
    @DisplayName("the slug is lowercase, accent-free and /-separated; any separator inside a sub becomes a dash")
    void slugs() {
        Map<String, String> esperados = Map.of(
                "Cómoda y Cajonera", "comoda-y-cajonera",
                "1 1/2 Plaza", "1-1-2-plaza",
                "Urbana / Fixie", "urbana-fixie",
                "ñandú", "nandu",
                "  80 plus ", "80-plus");
        esperados.forEach((entrada, slug) -> assertThat(SegmentoResolver.slugDe(entrada)).isEqualTo(slug));
        assertThat(hoja("Accesorio de Celular", "Funda", null).slug()).isEqualTo("accesorio-de-celular/funda");
    }

    @Test
    @DisplayName("the path runs from the leaf to the category root, and its slugs are the persisted node slugs")
    void rutaDeLaHojaALaRaiz() {
        assertThat(hoja("Almacenamiento", "nvme", new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME)).ruta())
                .containsExactly("almacenamiento/nvme/1tb", "almacenamiento/nvme", "almacenamiento");
        assertThat(hoja("Almacenamiento", "nvme", null).ruta()).containsExactly("almacenamiento/nvme", "almacenamiento");
        assertThat(hoja("Remera", "", null).ruta()).containsExactly("remera");
    }

    @Test
    @DisplayName("a capacity without a sub hangs from the category node, so the path skips the sub level")
    void rutaConCapacidadSinSub() {
        assertThat(hoja("RAM", null, new AtributosRam("DDR5", 16, "DIMM", 5600, 1, 16)).ruta())
                .containsExactly("ram/16gb", "ram");
    }

    @Test
    @DisplayName("the first element of the path is the leaf slug")
    void laRutaEmpiezaEnLaHoja() {
        Hoja h = hoja("Cooler", "líquida", new AtributosCooler(TipoCooler.LIQUIDO, 240, null, 0, List.of()));
        assertThat(h.ruta().get(0)).isEqualTo(h.slug());
        assertThat(h.ruta()).hasSize(3);
    }
}

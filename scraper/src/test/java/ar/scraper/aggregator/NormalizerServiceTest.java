package ar.scraper.aggregator;

import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Epic("Aggregation & Grouping")
@Feature("Normalizer Orchestration")
@DisplayName("NormalizerService — gymrat tagging orchestration + legacy-ctor defaults")
class NormalizerServiceTest {

    private final NormalizerService service = NormalizerServiceTestFactory.create();

    @Test
    void productLegacyConstructorDefaultsSubCategoriaToEmpty() {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Nombre")
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria("Remera")
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
        assertThat(p.subCategoria()).isEqualTo("");
    }

    @Test
    void unPerfumeGuardadoComoOtrosSaleDeSuplementos() {
        Product guardado = Product.builder().sitio("Kevingston").nombre("EDT Kevingston 20 50 ML").url("http://url")
                .categoria("Otros").rubro("suplementos").build();
        assertThat(service.normalizar(List.of(guardado)).get(0))
                .extracting(Product::categoria, Product::subCategoria, Product::rubro)
                .containsExactly("Perfume", "Eau de Toilette", "belleza");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "JAPAN KEY RINGS KIRBY - KIRBY WITH CANDY - LLAVERO KIRBY PLUSH | Llavero",
            "The Legend of Zelda: Tears of the Kingdom - JUEGO + Candy LINK 8Bit - COMBO SWEET | Videojuego",
            "The Legend of Zelda: Tears of the Kingdom - JUEGO + PRO CONTROLLER - COMBO 3 | Videojuego",
            "Kirby USB DESK FAN New Model ! (ventilador oficial de Kirby, se conecta por USB a cualquier puerto!) | Ventilador",
            "Sanrio - Mini FunkyFans with candies (Ventilador de mano con Caramelos) | Ventilador",
            "Super Mario Watch Projector W/Candy -Real Watch Projects - Reloj | Reloj",
            "Snes Controller Candies | Alimentos"})
    void loQueTraeCaramelosNoEsUnCaramelo(String nombre, String categoria) {
        Product guardado = Product.builder().sitio("Hadriatica").nombre(nombre).url("http://url")
                .categoria("Alimentos").rubro("suplementos").build();
        assertThat(service.normalizar(List.of(guardado, guardado.toBuilder().categoria("").rubro("").build())))
                .extracting(Product::categoria).containsOnly(categoria);
    }

    @ParameterizedTest(name = "{1} -> {2}")
    @CsvSource(delimiter = '|', value = {
            "Easy | Pizarra 60x80 Cm Corcho Marco Metal Negro | Librería | oficina",
            "Easy | Broches para Ropa Plástico 16 Un Bettanin | Organización | oficina",
            "Easy | Porta Celular Plástico 6X4X10 Cm Loop Bags | Accesorio de Celular | celulares",
            "Easy | Aro Fibra de Vidrio 38 Cm Radost | Accesorio de Fitness | deporte",
            "Somosrex | Escritorio Paris 2 Cajones Blanco Centro Estant | Escritorio | oficina"})
    void loRescatadoDeOtrosNoVuelveAlRenormalizar(String sitio, String nombre, String categoria, String rubro) {
        List<Product> pasada = List.of(Product.builder().sitio(sitio).nombre(nombre).url("http://url")
                .categoria("Otros").rubro("construccion").build());
        for (int i = 0; i < 3; i++) {
            pasada = service.normalizar(pasada);
            assertThat(pasada).extracting(Product::categoria, Product::rubro).containsExactly(tuple(categoria, rubro));
        }
    }

    @Test
    void unProductoDeOtroRubroNoSeRescata() {
        Product guardado = Product.builder().sitio("Easy").nombre("Pizarra 60x80 Cm Corcho Marco Metal Negro").url("http://url")
                .categoria("Otros").rubro("deporte").build();
        assertThat(service.normalizar(List.of(guardado))).extracting(Product::categoria).containsExactly("Otros");
    }

    @Step("Normalize product: {nombre} / {marca} / {categoria}")
    private Product normalizarUno(String nombre, String marca, String categoria) {
        Product in = Product.builder()
                .sitio("Freres")
                .nombre(nombre)
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria(categoria)
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .build();
        return service.normalizar(List.of(in)).get(0);
    }

    @Test
    void gymratMarcaDeportivaSinKeywordEsGymrat() {
        assertThat(normalizarUno("Remera Sportswear", "Nike", "Remera").gymrat()).isTrue();
        assertThat(normalizarUno("Buzo Reverse Weave", "Champion", "Buzo").gymrat()).isTrue();
        assertThat(normalizarUno("Campera Rival Fleece", "Under Armour", "Campera").gymrat()).isTrue();
    }

    @Test
    void gymratMarcaNoDeportivaSinKeywordNoEsGymrat() {
        assertThat(normalizarUno("Remera Oversize Básica", "Lacoste", "Remera").gymrat()).isFalse();
    }

    @Test
    void gymratGuardCalzadoGanaSobreMarca() {
        assertThat(normalizarUno("Zapatillas Air Max", "Nike", "Zapatilla Running").gymrat()).isFalse();
    }

    @Test
    void normalizarProductoPreservesVisualAttrs() {
        Product.VisualAttrs visual = new Product.VisualAttrs("oversize", "liso", "cuello redondo", "blanco");
        Product in = Product.builder()
                .sitio("Freres")
                .nombre("Remera con visual")
                .precio(1000.0)
                .precioOriginal(null)
                .url("http://url")
                .imagenUrl("http://img")
                .categoria("Remera")
                .genero("hombre")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visual)
                .build();

        Product out = service.normalizar(List.of(in)).get(0);

        assertThat(out.visual()).isEqualTo(visual);
    }

    @Test
    void clubKitGetsTheSportAndIsCasaca() {
        Product out = normalizarUno("Camiseta adidas Titular Boca Juniors 26/27 de Hombre", "adidas", "Remera");

        assertThat(out.deporte()).isEqualTo("futbol");
        assertThat(out.categoria()).isEqualTo("Casaca");
    }

    @Test
    void everydayGarmentHasNoSport() {
        assertThat(normalizarUno("Remera Timberland Kennebec River Tree", "Timberland", "Remera").deporte()).isEmpty();
    }
}

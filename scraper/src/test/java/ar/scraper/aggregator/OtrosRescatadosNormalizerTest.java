package ar.scraper.aggregator;

import ar.scraper.aggregator.normalize.ReubicacionPorNombre;
import ar.scraper.aggregator.normalize.CategoryClassifier;
import ar.scraper.aggregator.normalize.GenderResolver;
import ar.scraper.aggregator.normalize.GymratTagger;
import ar.scraper.aggregator.normalize.PackQuantityDetector;
import ar.scraper.aggregator.normalize.SizeNormalizer;
import ar.scraper.aggregator.normalize.SportResolver;
import ar.scraper.aggregator.normalize.SubcategoryResolver;
import ar.scraper.catalog.SitioCategoriaPort;
import ar.scraper.classification.BrandExtractor;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.model.Product;
import ar.scraper.testsupport.TestRubros;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("Clasificación")
@Feature("Otros rescatados")
@DisplayName("uncategorized home rows are placed by name, and only those")
class OtrosRescatadosNormalizerTest {

    private static final int HOJA = 7;

    private static Product normalizar(String raw, String nombre, String rubro) {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of(
                "libre", new SiteRegistry.Sitio("Libre", "libre", "vtex", false, null, "db", false, "construccion")));
        SitioCategoriaPort arbol = mock(SitioCategoriaPort.class);
        when(arbol.categoriaPorOrigen("Libre")).thenReturn(Map.of(HOJA, raw));
        NormalizerService normalizer = new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(),
                new BrandExtractor(), new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(),
                TestRubros.resolver(registry), new GymratTagger(), new SportResolver(), registry, arbol);
        Product p = Product.builder().sitio("Libre").nombre(nombre).categoria(raw).url("https://x/" + nombre)
                .sitioCategoriaOrigenId(HOJA).rubro(rubro).build();
        return normalizer.normalizar(List.of(p)).get(0);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Cepillo Dental Colgate Twister|Higiene Personal",
        "Kit Alarma Domiciliaria Gadnic|Seguridad del Hogar",
        "Soga Polipropileno Trenzada 10 Mm|Soga y Cadena",
        "Burlete Autoadhesivo 5 Mts|Burlete",
        "Rejilla Lineal 55 Cm|Rejilla y Desagüe",
        "Esmalte Poliuretanico Blanco|Pintura",
    })
    void rescate(String nombre, String categoria) {
        assertThat(normalizar("Otros", nombre, "construccion").categoria()).isEqualTo(categoria);
    }

    @Test
    @DisplayName("rows of other rubros and rows already classified stay where they are")
    void noToca() {
        assertThat(normalizar("Otros", "Cadena Acero Galvanizada 3 M", "indumentaria").categoria()).isEqualTo("Otros");
        assertThat(normalizar("Otros", "Guitarra Criolla Clásica", "hogar").categoria()).isEqualTo("Otros");
        assertThat(normalizar("Otros", "Soga de Saltar Randers", "hogar").categoria()).isNotEqualTo("Soga y Cadena");
    }

    @Test
    @DisplayName("a rescued row survives a renormalize, where its stored categoria is the raw one and its rubro already moved")
    void segundaPasada() {
        assertThat(normalizar("Higiene Personal", "Cepillo Dental Colgate Twister", "belleza").categoria()).isEqualTo("Higiene Personal");
    }

    @Test
    @DisplayName("hairdressing scissors and water heater parts leave the leaf's categoria")
    void piezasQueNoSonDeLaHoja() {
        assertThat(ReubicacionPorNombre.aplicar("Higiene Personal", "Tijera Kiepe 2117", "")).isEqualTo("Cuidado Personal");
        assertThat(ReubicacionPorNombre.aplicar("Accesorio de Caño", "Diafragma para Calefón K3H", ""))
                .isEqualTo("Repuesto de Electrodoméstico");
    }
}

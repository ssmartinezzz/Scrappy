package ar.scraper.aggregator;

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
@Feature("Obra y auto partidos")
@DisplayName("lighting, tyres, paint and tool rows land in their own categoria")
class ObraYAutoPartidosNormalizerTest {

    private static final int HOJA = 7;

    private static Product normalizar(String raw, String nombre) {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of(
                "libre", new SiteRegistry.Sitio("Libre", "libre", "vtex", false, null, "db", false, "construccion")));
        SitioCategoriaPort arbol = mock(SitioCategoriaPort.class);
        when(arbol.categoriaPorOrigen("Libre")).thenReturn(Map.of(HOJA, raw));
        NormalizerService normalizer = new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(),
                new BrandExtractor(), new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(),
                TestRubros.resolver(registry), new GymratTagger(), new SportResolver(), registry, arbol);
        Product p = Product.builder().sitio("Libre").nombre(nombre).categoria(raw).url("https://x/" + nombre)
                .sitioCategoriaOrigenId(HOJA).build();
        return normalizer.normalizar(List.of(p)).get(0);
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}/{3}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
        "Iluminación|Velador Led Sensor Táctil|Lámpara y Aplique|Velador",
        "Iluminación|Led Bulbo Cálida E27 7 W|Lamparita|-",
        "Iluminación|Reflector Led 50w Exterior|Reflector|-",
        "Iluminación|Guirnalda Exterior E27 10 Mts|Iluminación de Exterior|Guirnalda",
        "Iluminación|Aplique Exterior Chapa G9 Negro|Iluminación de Exterior|Aplique",
        "Iluminación|Portalámpara Cerámico E27 Blanco|Tira LED y Accesorio de Iluminación|Portalámpara",
        "Iluminación|Toma Doble Universal Macroled|Llave de Luz|Tomacorriente",
        "Accesorio de Auto|Neumático Michelin 225/55 R16|Neumático|Cubierta",
        "Batería de Auto|Batería para Auto 12X75 50AH|Batería de Auto|-",
        "Batería de Auto|Bateria A23 12V X 4 Un|Pila|-",
        "Batería de Auto|Cargador de Batería Automático 4 Amp|Herramienta de Auto|-",
        "Herramienta de Auto|Batería para Vehículo CLOREX L2 70 F|Batería de Auto|-",
        "Accesorio de Pintura|Entonador Universal de Pintura Verde|Pintura|-",
        "Accesorio de Pintura|Rodillo N10 Poliester|Accesorio de Pintura|Rodillo",
        "Vinilo Decorativo|Reproductor Vinilo Bluetooth Victrola|TV y Audio|Tocadiscos",
        "Herramienta Manual|Nivel Laser Rotativo 2 Ejes|Herramienta Eléctrica|-",
        "Accesorio de Herramienta|Disyuntor Bipolar Chint 25a|Térmica|-",
    })
    void corte(String raw, String nombre, String categoria, String sub) {
        Product p = normalizar(raw, nombre);

        assertThat(p.categoria()).isEqualTo(categoria);
        if (sub != null) assertThat(p.subCategoria()).isEqualTo(sub);
    }

    @Test
    @DisplayName("insulated hand tools stay hand tools and shaver blades are spare parts")
    void queSeQueda() {
        assertThat(normalizar("Herramienta Manual", "Destornillador Plano 1000V 3x75 Mm").categoria())
                .isEqualTo("Herramienta Manual");
        assertThat(normalizar("Otros", "Cuchillas De Afeitadora Philips").categoria())
                .isEqualTo("Repuesto de Electrodoméstico");
        assertThat(normalizar("Otros", "Recortadora Corporal MANSCAPED").categoria()).isEqualTo("Cuidado Personal");
    }
}

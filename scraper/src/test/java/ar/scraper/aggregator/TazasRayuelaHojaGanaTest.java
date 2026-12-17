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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("V177: on Tazas Rayuela the store leaf outranks the name")
class TazasRayuelaHojaGanaTest {

    private static final String SITIO = "Tazas Rayuela";
    private static final String BAZAR = "Bazar";
    private static final String MATE = "Mate y Accesorios";

    private final NormalizerService normalizer = normalizer();

    private static NormalizerService normalizer() {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of("tazasrayuela",
                new SiteRegistry.Sitio(SITIO, "tazasrayuela", "empretienda", false, "hogar", "config", true)));
        SitioCategoriaPort arbol = mock(SitioCategoriaPort.class);
        when(arbol.categoriaPorOrigen(SITIO)).thenReturn(Map.of(
                3997007, BAZAR, 3997008, BAZAR, 3790503, BAZAR, 4406548, BAZAR, 4590699, BAZAR, 3997016, "Termo y Botella"));
        when(arbol.subCategoriaPorOrigen(SITIO)).thenReturn(Map.of(
                3997007, MATE, 3997008, MATE, 3790503, MATE, 4406548, MATE, 4590699, "Vajilla y Servicio", 3997016, "Termo"));
        return new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(), new BrandExtractor(),
                new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(), TestRubros.resolver(registry),
                new GymratTagger(), new SportResolver(), registry, arbol);
    }

    private Product normalizar(String nombre, String cruda, int hoja) {
        Product p = Product.builder().sitio(SITIO).nombre(nombre).url("https://x/" + nombre).categoria(cruda)
                .sitioCategoriaOrigenId(hoja).build();
        return normalizer.normalizar(List.of(p)).get(0);
    }

    @ParameterizedTest(name = "[{index}] {0} -> {3} / {4}")
    @CsvSource(delimiter = '|', textBlock = """
        Criollo - Purma            | Mates de calabaza         | 3997007 | Bazar           | Mate y Accesorios
        Criollo Denim Celeste      | Mates de calabaza         | 3997007 | Bazar           | Mate y Accesorios
        Huevito con virola         | Mates                     | 3997008 | Bazar           | Mate y Accesorios
        Media Canasta - Donna      | Bolsos y canastas materas | 3790503 | Bazar           | Mate y Accesorios
        Matera Denim               | Bolsos y canastas materas | 3790503 | Bazar           | Mate y Accesorios
        Bombilla Torzada           | Almohadon matero          | 4406548 | Bazar           | Mate y Accesorios
        Budinera Bruna             | Ensaladeras y bowls       | 4590699 | Bazar           | Molde y Asadera
        Ensaladera Bruna           | Ensaladeras y bowls       | 4590699 | Bazar           | Vajilla y Servicio
        Botella bicolor - Botanica | Termos                    | 3997016 | Termo y Botella | Botella
        """)
    void leafDecidesCategoryAndTheNameRefinesTheSub(String nombre, String cruda, int hoja, String categoria, String sub) {
        Product p = normalizar(nombre, cruda, hoja);

        assertThat(p.categoria()).isEqualTo(categoria);
        assertThat(p.subCategoria()).isEqualTo(sub);
        assertThat(p.rubro()).isEqualTo("hogar");
    }

    @Test
    @DisplayName("an unmapped leaf stays Otros")
    void unmappedLeafStaysOtros() {
        assertThat(normalizar("Escarapela Lazos", "Escarapelas", 4342551).categoria()).isEqualTo("Otros");
    }
}

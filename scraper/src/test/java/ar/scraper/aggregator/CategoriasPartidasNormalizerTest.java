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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("Normalization")
@Feature("Categorías partidas")
@DisplayName("NormalizerService — the six split categories end in the right categoria, sub and rubro")
class CategoriasPartidasNormalizerTest {

    private static final int HOJA_ACCESORIOS = 7;
    private static final int HOJA_CELULARES = 8;
    private static final int HOJA_TV = 9;

    private final NormalizerService normalizer = normalizer();

    private static NormalizerService normalizer() {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of(
                "libre", new SiteRegistry.Sitio("Libre", "libre", "vtex", false, null, "db", false, null),
                "fravega", new SiteRegistry.Sitio("Fravega", "fravega", "vtex", false, null, "db", false, "electrodomesticos")));
        SitioCategoriaPort arbol = mock(SitioCategoriaPort.class);
        when(arbol.categoriaPorOrigen("Fravega")).thenReturn(Map.of(HOJA_ACCESORIOS, "Celular", HOJA_CELULARES, "Celular", HOJA_TV, "TV y Audio"));
        when(arbol.subCategoriaPorOrigen("Fravega")).thenReturn(Map.of(HOJA_ACCESORIOS, "Funda", HOJA_CELULARES, "Smartphone"));
        return new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(), new BrandExtractor(),
                new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(), TestRubros.resolver(registry),
                new GymratTagger(), new SportResolver(), registry, arbol);
    }

    private Product normalizar(String nombre) {
        return normalizar("Libre", nombre, null);
    }

    private Product normalizar(String sitio, String nombre, Integer hoja) {
        Product p = Product.builder().sitio(sitio).nombre(nombre).url("https://x/" + nombre).sitioCategoriaOrigenId(hoja).build();
        return normalizer.normalizar(List.of(p)).get(0);
    }

    private static void esperar(Product p, String categoria, String sub, String rubro) {
        assertThat(p.categoria()).as(p.nombre()).isEqualTo(categoria);
        assertThat(p.subCategoria()).as(p.nombre()).isEqualTo(sub);
        assertThat(p.rubro()).as(p.nombre()).isEqualTo(rubro);
    }

    @Test
    @DisplayName("a phone stays Celular/Smartphone and its case, charger and power bank are Accesorio de Celular with the same subs")
    void celular() {
        esperar(normalizar("Celular Samsung Galaxy A15 128GB 4GB RAM Negro"), "Celular", "Smartphone", "celulares");
        esperar(normalizar("Funda Silicona para iPhone 15 Pro"), "Accesorio de Celular", "Funda", "celulares");
        esperar(normalizar("Cargador Samsung 25W USB-C para Galaxy S23"), "Accesorio de Celular", "Cargador", "celulares");
        esperar(normalizar("Power Bank Xiaomi 10000 mAh"), "Accesorio de Celular", "Batería Externa", "celulares");
    }

    @Test
    @DisplayName("a Fravega accessory leaf keeps its sub (Funda) under Accesorio de Celular, and the phone leaf keeps Smartphone")
    void hojaDeFravega() {
        esperar(normalizar("Fravega", "FUN.TPU GRIS A15", HOJA_ACCESORIOS), "Accesorio de Celular", "Funda", "celulares");
        esperar(normalizar("Fravega", "Moto G54 5G 256GB", HOJA_CELULARES), "Celular", "Smartphone", "celulares");
    }

    @Test
    @DisplayName("ink and toner go to Insumo de Impresión with their sub; a printer stays in Impresión")
    void impresion() {
        esperar(normalizar("Toner Alternativo Gneiss GN-TO285U Para HP 85A"), "Insumo de Impresión", "toner", "tecnologia");
        esperar(normalizar("Botella de Tinta Epson T544520 CMYK"), "Insumo de Impresión", "tinta", "tecnologia");
        assertThat(normalizar("Impresora Multifuncion HP Smart Tank 585 Wifi").categoria()).isEqualTo("Impresión");
    }

    @Test
    @DisplayName("a watch strap, thermal paste, an appliance spare and a TV mount leave their parent with an empty sub")
    void restoDeLosCortes() {
        esperar(normalizar("Malla Correa Metalica Smartwatch Negro 20mm"), "Correa de Reloj", "", "tecnologia");
        esperar(normalizar("Pasta Térmica Corsair XTM60 Alto Rendimiento"), "Pasta Térmica", "", "tecnologia");
        esperar(normalizar("Fravega", "Soporte para TV de 32-70\" fijo en pared hasta 45kg NISUTA", HOJA_TV), "Soporte TV", "", "electrodomesticos");
    }

    @Test
    @DisplayName("a stand that does not say TV stays in TV y Audio with its Soporte sub, so the microphone arm is not a TV mount")
    void soporteQueNoEsDeTv() {
        esperar(normalizar("Fravega", "Soporte para Antena Starlink V4", HOJA_TV), "TV y Audio", "Soporte", "electrodomesticos");
    }

    @Test
    @DisplayName("control: a cooler, a watch and a TV are not cut")
    void loQueNoSeCorta() {
        assertThat(normalizar("Cooler Líquido Corsair H100i 240mm AIO").categoria()).isEqualTo("Cooler");
        assertThat(normalizar("Smartwatch Xiaomi Redmi Watch 5").categoria()).isEqualTo("Reloj");
        assertThat(normalizar("Smart TV Samsung 50 pulgadas 4K").categoria()).isEqualTo("TV y Audio");
    }
}

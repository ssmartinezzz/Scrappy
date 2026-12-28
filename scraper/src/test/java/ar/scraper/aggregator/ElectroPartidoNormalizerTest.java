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
import ar.scraper.classification.CategoriasPartidas;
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
@Feature("Electrodomésticos partidos")
@DisplayName("each kind of appliance has its own categoria")
class ElectroPartidoNormalizerTest {

    private static final int HOJA = 7;

    private static Product normalizar(String raw, String nombre) {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of(
                "libre", new SiteRegistry.Sitio("Libre", "libre", "vtex", false, null, "db", false, "electrodomesticos")));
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
        "Pequeño Electrodoméstico|Cafetera Express Unnic Cofismart|Cafetera|Express",
        "Pequeño Electrodoméstico|Cafetera Nespresso Essenza Mini|Cafetera|Cápsulas",
        "Pequeño Electrodoméstico|Cafetera de Filtro Atma Ca2180|Cafetera|Filtro",
        "Pequeño Electrodoméstico|Molinillo de Café Moulinex AR110858|Cafetera|Molinillo",
        "Pequeño Electrodoméstico|Cafetera Bialetti Moka Express 3 Tazas|Bazar|-",
        "Pequeño Electrodoméstico|Licuadora Philips Turbo|Licuadora y Procesadora|Licuadora",
        "Pequeño Electrodoméstico|Picadora Moulinex 500W|Licuadora y Procesadora|Picadora",
        "Pequeño Electrodoméstico|Batidora Planetaria Liliana|Batidora y Mixer|Batidora de Pie",
        "Pequeño Electrodoméstico|Mixer Philco PH850 600W|Batidora y Mixer|Mixer",
        "Pequeño Electrodoméstico|Freidora Sin Aceite Midea 5L|Freidora de Aire|-",
        "Pequeño Electrodoméstico|Horno Eléctrico BGH con Air Fryer 30L|Horno|-",
        "Pequeño Electrodoméstico|Pava Eléctrica Atma 1.7L|Pava Eléctrica|-",
        "Pequeño Electrodoméstico|Waflera Atma W021|Tostadora y Sandwichera|Waflera",
        "Pequeño Electrodoméstico|Secador de Pelo Conair 1875W|Cuidado Personal|Secador de Pelo",
        "Pequeño Electrodoméstico|Máquina de Coser Singer M1505|Plancha y Costura|Máquina de Coser",
        "Pequeño Electrodoméstico|Balanza de Cocina Aspen|Balanza|Cocina",
        "Pequeño Electrodoméstico|Yogurtera Atma 7 Frascos|Pequeño Electrodoméstico|-",
        "Cocina y Horno|Cocina Whirlpool 56cm Multigas|Cocina|-",
        "Cocina y Horno|Anafe Eléctrico Drean 60 cm|Anafe|-",
        "Cocina y Horno|Microondas Atma 28L|Microondas|-",
        "Heladera|Freezer Vertical Gafa 168 lts|Freezer|-",
        "Heladera|Cava de Vinos Electrolux 8 Botellas|Cava y Exhibidora|Cava",
        "Heladera|Heladera Conservadora Portatil 32l|Conservadora|-",
        "Heladera|Heladera Drean No Frost 364L|Heladera|Heladera",
        "Lavarropas|Secarropas Drean 10 Kg|Secarropas|-",
        "Lavarropas|Lavavajillas BGH 14 Cubiertos|Lavavajillas|-",
        "Lavarropas|Lavasecarropas Drean 8/5kg|Lavarropas|Lavasecarropas",
        "Campana y Extractor|Campana Extractora Llanos 60|Campana|-",
        "Campana y Extractor|Purificador Spar Eccos 1|Purificador de Cocina|-",
        "Campana y Extractor|Extractor de Aire 10 Cm Hydra|Extractor|-",
        "Campana y Extractor|Extractor De Polvo Para Uñas Gadnic|Cuidado Personal|-",
        "Calefactor|Salamandra Tromen Austral 9000|Calefactor|Salamandra y Leña",
        "Calefactor|Calefactor Tiro Natural Calden 6000|Calefactor|Tiro Natural",
        "Calefactor|Toallero Eléctrico 90 W|Calefactor|Toallero",
        "Calefactor|Kit Instalación de Techo Enlozado 8|Repuesto de Electrodoméstico|-",
        "Aspiradora|Bolsas para Aspiradora Karcher|Repuesto de Electrodoméstico|-",
        "Aspiradora|Máquina de Coser Janome 2030|Plancha y Costura|Máquina de Coser",
        "Cuidado del Cabello|Cepillo Secador De Pelo 3 en 1|Cuidado Personal|Secador de Pelo",
    })
    void corte(String raw, String nombre, String categoria, String sub) {
        Product p = normalizar(raw, nombre);

        assertThat(p.categoria()).isEqualTo(categoria);
        if (sub != null) assertThat(p.subCategoria()).isEqualTo(sub);
    }

    @Test
    @DisplayName("renormalizing the new categoria keeps it, and the ML cannot move it back")
    void estable() {
        assertThat(normalizar("Freezer", "Freezer Vertical Gafa 168 lts").categoria()).isEqualTo("Freezer");
        assertThat(normalizar("Cocina", "Cocina Whirlpool 56cm Multigas").categoria()).isEqualTo("Cocina");
        assertThat(CategoriasPartidas.volveriaAlOrigen("Cafetera", "Pequeño Electrodoméstico")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Freezer", "Heladera")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Heladera", "Freezer")).isFalse();
    }
}

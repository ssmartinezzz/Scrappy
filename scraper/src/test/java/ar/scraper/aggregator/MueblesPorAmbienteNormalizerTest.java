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
@Feature("Muebles de interior y exterior")
@DisplayName("indoor and outdoor furniture never share a categoria")
class MueblesPorAmbienteNormalizerTest {

    private static final int HOJA = 7;

    private static Product normalizar(String ruta, String raw, String nombre) {
        SiteRegistry registry = SiteRegistry.forTesting(Map.of(
                "libre", new SiteRegistry.Sitio("Libre", "libre", "vtex", false, null, "db", false, "hogar")));
        SitioCategoriaPort arbol = mock(SitioCategoriaPort.class);
        if (ruta != null) when(arbol.rutaPorOrigen("Libre")).thenReturn(Map.of(HOJA, ruta));
        NormalizerService normalizer = new NormalizerService(new PackQuantityDetector(), new CategoryClassifier(),
                new BrandExtractor(), new GenderResolver(), new SizeNormalizer(), new SubcategoryResolver(),
                TestRubros.resolver(registry), new GymratTagger(), new SportResolver(), registry, arbol);
        Product p = Product.builder().sitio("Libre").nombre(nombre).categoria(raw).url("https://x/" + nombre)
                .sitioCategoriaOrigenId(ruta == null ? null : HOJA).build();
        return normalizer.normalizar(List.of(p)).get(0);
    }

    @ParameterizedTest(name = "{0} | {1} -> {2}/{3}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
        "Jardín y Aire Libre > Muebles de exterior > Sillas, sillones y bancos|Silla Acero Outzen Ema|Silla de Exterior|",
        "Hogar y Jardín > Jardín y Exterior > Mesas de jardín|Mesa Redonda Cassino Tramontina|Mesa de Exterior|",
        "Aire Libre > Camping > Sillas y mesas plegables|Sillon Aimaretti Plegable|Sillón de Exterior|",
        "Jardín > Sillas|Silla Smile Blanca|Silla de Exterior|",
        "Muebles > Comedor > Mesas de comedor|Mesa de Exterior Niza 90x90|Mesa de Exterior|",
        "-|Silla de Camping Plegable Tipo Director Roja|Silla de Exterior|",
        "-|Banqueta Plegable Reforzada Camping Azul|Silla de Exterior|",
        "-|Sillón Columpio Hamaca 3 Cuerpos Con Toldo|Sillón de Exterior|",
        "-|Set de Jardín con Mesa Plegable y 4 Sillas de Acero|Juego de Jardín|Comedor",
        "-|Juego de Jardín y Balcón Bistro 3 Piezas: Mesa Redonda y 2 Sillas|Juego de Jardín|Bistró",
        "Jardín y Aire Libre > Muebles de exterior > Set de Muebles|Set Living Ratán 3 Piezas Outzen|Juego de Jardín|Living",
        "-|Banco Plegable de Plástico para Jardín y Camping|Mueble de Exterior|",
        "Muebles > Comedor > Juegos de comedor|Juego de Comedor Mesa con 6 Sillas Madrid|Juego de Comedor|",
        "Muebles > Living > Futones y sillones|Sillón 3 Cuerpos Blanco Rattan|Sillón|Sofá",
        "Muebles > Comedor > Sillas de comedor|Silla 45x45 Simil Rattan Blanco Nairobi|Silla|comedor",
        "Muebles > Comedor > Sillas de comedor|Silla Plegable Metal Gris Auditorium|Silla|comedor",
        "-|Banqueta Tolix Con Respaldo Bajo Metal Blanco|Silla|Banqueta y Taburete",
        "Muebles > Comedor > Banquetas y Banquitos Auxiliares|Banqueta Milano Cuerina Blanca|Silla|Banqueta y Taburete",
        "Herramientas > Almacenaje > Bancos de trabajo|banco trabajo madera 126x62x86 cm|Caja de Herramientas|",
        "-|Mesa Comedor Nórdica Redonda Negra 100cm|Mesa|Mesa de Comedor",
        "Muebles > Comedor y Living > Mesas|Mesa Plegable Acero Negro 60x60|Mesa|",
        "Hogar, jardín y tiempo libre > Muebles > Comedor|Mesa Ratona Roble|Mesa|Mesa Ratona",
    })
    void ambiente(String ruta, String nombre, String categoria, String sub) {
        Product p = normalizar(ruta, ruta, nombre);

        assertThat(p.categoria()).isEqualTo(categoria);
        assertThat(p.subCategoria()).isEqualTo(sub == null ? "" : sub);
    }

    @Test
    @DisplayName("office and gaming chairs are not moved")
    void sillasDeEscritorio() {
        Product oficina = normalizar(null, null, "Silla De Oficina Ergonómica Mesh Negra");
        Product gamer = normalizar(null, null, "Silla Gamer Reclinable Roja");

        assertThat(oficina.categoria()).isEqualTo("Silla");
        assertThat(oficina.subCategoria()).isEqualTo("oficina");
        assertThat(gamer.categoria()).isEqualTo("Silla");
        assertThat(gamer.subCategoria()).isEqualTo("gamer");
    }

    @ParameterizedTest
    @CsvSource({"Mesa de Exterior,Mesa Redonda Cassino", "Silla de Exterior,Silla Smile Blanca", "Juego de Jardín,Mesa + 2 Sillas Kaboo"})
    @DisplayName("a stored outdoor categoria survives a renormalize without a site tree")
    void estable(String guardada, String nombre) {
        assertThat(normalizar(null, guardada, nombre).categoria()).isEqualTo(guardada);
    }

    @Test
    @DisplayName("the ML guard never sends a moved row back to a categoria that mixes it")
    void guardDeMl() {
        assertThat(CategoriasPartidas.volveriaAlOrigen("Juego de Jardín", "Mueble de Exterior")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Juego de Comedor", "Mesa")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Silla de Exterior", "Silla")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Silla", "Mueble de Exterior")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Silla", "Silla de Exterior")).isFalse();
    }
}

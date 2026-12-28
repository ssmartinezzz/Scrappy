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
@Feature("Muebles partidos")
@DisplayName("each kind of furniture has its own categoria")
class MueblesPartidosNormalizerTest {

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

    @ParameterizedTest(name = "{0} | {1} | {2} -> {3}/{4}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
        "-|Mueble|Combo De Cocina Madesa Glamy 120cm Con Mesada|Mueble de Cocina|Cocina Modular",
        "-|Mueble|Combo Alacena Y Bajo Mesada Madesa Emilly|Mueble de Cocina|Cocina Modular",
        "-|Mueble|Alacena Delos Lux 1.20|Mueble de Cocina|Alacena",
        "-|Mueble|Mueble Organizador Porta Microondas 2 Puertas|Mueble de Cocina|Portahorno",
        "-|Mesa|Mesada de Cocina con Bacha 140 Durafort|Mueble de Cocina|Mesada",
        "-|Otros|Mesada con Bacha 80 Durafort Mm951|Mueble de Cocina|Mesada",
        "-|Mesa|Rack Flotante para TV Madesa Alfa 180 cm|Rack de TV|",
        "-|Placard|Mesa de Luz Benethon 3 Cajones|Mesa de Luz|",
        "-|Placard|Chifonier Mosconi Pack 5 Cajones|Cómoda y Chifonier|",
        "-|Mesa|Biblioteca Mosconi con Estantes|Biblioteca|",
        "-|Mesa|Bahiut de Comedor Xanaes|Vajillero y Aparador|",
        "-|Placard|Botinero Milenial Melamina|Zapatero|",
        "-|Mueble|Placard Ropero 12 Puertas Con Baulera|Placard|",
        "-|Placard|Juego De 6 Patas De Pvc Para Placard Ropero|Herraje|",
        "-|Placard|Cuna Mosconi Maya con Colchón|Artículo de Bebé|",
        "Jardín y Aire Libre > Depósitos de jardín|Placard|Armario Alto Polipropileno Gris Quadra|Depósito de Jardín|",
        "Muebles > Dormitorio > Placards|Placard|Armario Alto Polipropileno Gris Quadra|Placard|",
        "-|Mueble|Taburete Look 65x29 Cm Negro|Silla|",
        "-|Mueble de Exterior|Banco Tabla Abdominal Randers Arg-207|Equipamiento Deportivo|",
        "-|Sillón|Huevito Pebble 360 Pro2 Maxi Cosi|Artículo de Bebé|",
        "-|Sillón|Butaca Bebesit 9028-An|Artículo de Bebé|",
        "-|Sillón|Butaca 1 Cuerpo Tapizada Lino|Sillón|",
        "-|Mueble|Mueble Organizador Bambú|Mueble|",
        "-|Mesa|Mesa Cuadrada Olmo + 4 sillas Tulum Negras|Juego de Comedor|",
        "-|Mesa|mesa eames blanca 80 cm 4 sillas jacobs|Juego de Comedor|",
        "-|Mesa|Mesa comedor nórdica 120 + 4 Sillas varilla|Juego de Comedor|",
        "-|Mesa|Mesa de Comedor Madesa 4 Puestos|Mesa|",
        "-|Mesa|Mesa de Comedor 140 para 4 sillas|Mesa|",
        "-|Mesa|Mesa de Comedor 140 sin sillas|Mesa|",
        "-|Mueble|Fregadero de Acero Inoxidable Ditalia|Bacha|",
        "-|Mueble|Esquinero De Escritorio 60x60 Gris|Escritorio|",
    })
    void corte(String ruta, String raw, String nombre, String categoria, String sub) {
        Product p = normalizar(ruta, raw, nombre);

        assertThat(p.categoria()).isEqualTo(categoria);
        if (sub != null) assertThat(p.subCategoria()).isEqualTo(sub);
    }

    @Test
    @DisplayName("renormalizing the new categoria keeps it, and the ML cannot move it back")
    void estable() {
        assertThat(normalizar(null, "Mueble de Cocina", "Alacena Delos Lux 1.20").categoria()).isEqualTo("Mueble de Cocina");
        assertThat(normalizar(null, "Rack de TV", "Rack Nordico Tv 100").categoria()).isEqualTo("Rack de TV");
        assertThat(CategoriasPartidas.volveriaAlOrigen("Rack de TV", "Mueble")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Artículo de Bebé", "Sillón")).isTrue();
        assertThat(CategoriasPartidas.volveriaAlOrigen("Mueble", "Rack de TV")).isFalse();
    }
}

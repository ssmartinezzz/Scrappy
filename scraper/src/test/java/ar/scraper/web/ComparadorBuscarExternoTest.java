package ar.scraper.web;

import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.catalog.PreciosExternosPort;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@Epic("REST API")
@Feature("Comparador multi-sitio")
@Story("Búsqueda externa")
@DisplayName("ComparadorController — limpieza de query y slug de búsqueda")
class ComparadorBuscarExternoTest {

    private ComparadorController endpoints;

    @BeforeEach
    void setUp() {
        ScraperService service = mock(ScraperService.class);
        endpoints = new ComparadorController(service, mock(PreciosExternosPort.class),
                new CatalogoDerivadoCache(service, mock(GroupingService.class)));
    }

    private JsonNode responder(String q) {
        ResponseEntity<?> resp = endpoints.buscarExterno(q, null, "otro-sitio", null);
        return Wire.data(resp);
    }

    private String queryUsada(String q)  { return responder(q).path("queryUsada").asText(); }
    private String searchUrl(String q)   { return responder(q).path("searchUrl").asText(); }

    private String slug(String q) {
        return searchUrl(q).replace("https://listado.mercadolibre.com.ar/", "");
    }

    @Test
    @DisplayName("el slug baja los acentos a su vocal base")
    void elSlugBajaLosAcentos() {
        assertThat(slug("Camión Algodón")).isEqualTo("camion-algodon");
        assertThat(slug("Niño Pequeño")).isEqualTo("nino-pequeno");
        assertThat(slug("Àèìòù")).isEqualTo("aeiou");
    }

    @Test
    @DisplayName("una palabra que empieza con letra de talle seguida de acento queda entera")
    void noSeComeLaPrimeraLetraDePalabrasAcentuadas() {
        assertThat(queryUsada("Móvil")).isEqualTo("Móvil");
        assertThat(queryUsada("Lápiz")).isEqualTo("Lápiz");
        assertThat(queryUsada("Sábana")).isEqualTo("Sábana");
        assertThat(queryUsada("Máscara Línea Sésamo")).isEqualTo("Máscara Línea Sésamo");
    }

    @Test
    @DisplayName("tampoco se come un color que es prefijo de una palabra acentuada")
    void noSeComeUnColorPrefijoDePalabraAcentuada() {
        assertThat(queryUsada("Campera Azulón")).isEqualTo("Campera Azulón");
    }

    @Test
    @DisplayName("los talles sueltos de verdad se siguen sacando")
    void losTallesSueltosDeVerdadSeSiguenSacando() {
        assertThat(queryUsada("Remera Oversize M")).isEqualTo("Remera Oversize");
        assertThat(queryUsada("Buzo Frisado S")).isEqualTo("Buzo Frisado");
        assertThat(queryUsada("Campera Puffer XL")).isEqualTo("Campera Puffer");
        assertThat(queryUsada("Mochila Urbana")).isEqualTo("Mochila Urbana");
    }

    @Test
    @DisplayName("el slug baja a minúscula, saca símbolos y une con guiones")
    void elSlugNormalizaYUneConGuiones() {
        assertThat(slug("Nike Air Force")).isEqualTo("nike-air-force");
        assertThat(slug("Adidas   Superstar")).isEqualTo("adidas-superstar");
        assertThat(slug("Puma RS-X!!")).isEqualTo("puma-rs-x");
    }

    @Test
    @DisplayName("searchUrl siempre apunta al listado canónico de Argentina")
    void searchUrlUsaElHostCanonico() {
        assertThat(searchUrl("Nike Air Force"))
                .startsWith("https://listado.mercadolibre.com.ar/");
    }

    @Test
    @DisplayName("quita talles, sueltos y con etiqueta")
    void quitaTalles() {
        assertThat(queryUsada("Nike Air Force talle XL")).isEqualTo("Nike Air Force");
        assertThat(queryUsada("Nike Air Force XXL")).isEqualTo("Nike Air Force");
        assertThat(queryUsada("Nike Air Force 42")).isEqualTo("Nike Air Force");
    }

    @Test
    @DisplayName("quita colores")
    void quitaColores() {
        assertThat(queryUsada("Nike Air Force Negro")).isEqualTo("Nike Air Force");
        assertThat(queryUsada("Nike Air Force Blanca")).isEqualTo("Nike Air Force");
    }

    @Test
    @DisplayName("quita marcadores de género")
    void quitaGenero() {
        assertThat(queryUsada("Campera Puffer de Hombre")).isEqualTo("Campera Puffer");
        assertThat(queryUsada("Campera Puffer unisex")).isEqualTo("Campera Puffer");
    }

    @Test
    @DisplayName("quita descriptores genéricos y códigos SKU largos")
    void quitaDescriptoresYSku() {
        assertThat(queryUsada("Nike Air Force original")).isEqualTo("Nike Air Force");
        assertThat(queryUsada("Nike Air Force 123456")).isEqualTo("Nike Air Force");
    }

    @Test
    @DisplayName("normaliza puntuación y espacios repetidos")
    void normalizaPuntuacionYEspacios() {
        assertThat(queryUsada("Nike, Air (Force)")).isEqualTo("Nike Air Force");
        assertThat(queryUsada("Nike   Air    Force")).isEqualTo("Nike Air Force");
    }

    @Test
    @DisplayName("trunca en el límite de palabra a 60 caracteres")
    void truncaEnLimiteDePalabra() {
        String largo = "Campera Rompeviento Impermeable Deportiva Premium Extendida Adicional Suplementaria";
        String limpia = queryUsada(largo);
        assertThat(limpia.length()).isLessThanOrEqualTo(60);
        assertThat(limpia).doesNotEndWith(" ");
    }

    @Test
    @DisplayName("si la limpieza deja todo vacío, cae al nombre original recortado")
    void siQuedaVacioCaeAlNombreOriginal() {
        assertThat(queryUsada("negro XL")).isNotBlank();
    }

    @Test
    @DisplayName("una query vacía o nula no rompe el endpoint")
    void queryVaciaNoRompe() {
        assertThat(responder("").has("searchUrl")).isTrue();
        assertThat(responder("").path("resultados")).isEmpty();
    }

    @Test
    @DisplayName("sin sitio mercadolibre no hay llamada externa: resultados vacíos")
    void sinSitioMercadolibreNoHayLlamadaExterna() {
        JsonNode body = responder("Nike Air Force");
        assertThat(body.path("resultados")).isEmpty();
        assertThat(body.has("searchUrl")).isTrue();
        assertThat(body.has("queryUsada")).isTrue();
        assertThat(body.has("resultados")).isTrue();
    }

    @Test
    @DisplayName("un viewer no escribe el cache compartido aunque haya resultados")
    void unViewerNoEscribeElCache() {
        PreciosExternosPort cache = mock(PreciosExternosPort.class);
        ScraperService service = mock(ScraperService.class);
        ComparadorController c = new ComparadorController(service, cache,
                new CatalogoDerivadoCache(service, mock(GroupingService.class)));

        c.persistirPreciosExternos(false, "https://tienda/p", "mercadolibre", List.of(Map.of()), true);

        verify(cache, never()).guardarPreciosExternos(any(), any(), any());
    }

    @Test
    @DisplayName("un ADMIN sí escribe el cache cuando hay resultados y url")
    void unAdminEscribeElCache() {
        PreciosExternosPort cache = mock(PreciosExternosPort.class);
        ScraperService service = mock(ScraperService.class);
        ComparadorController c = new ComparadorController(service, cache,
                new CatalogoDerivadoCache(service, mock(GroupingService.class)));

        c.persistirPreciosExternos(true, "https://tienda/p", "mercadolibre", List.of(Map.of()), true);

        verify(cache).guardarPreciosExternos("https://tienda/p", "mercadolibre", List.of(Map.of()));
    }
}

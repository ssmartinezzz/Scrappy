package ar.scraper.pages;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@DisplayName("FlintPage — a theme script rewrites the visible name and swaps photos for blob URLs")
class FlintPageTest {

    private static final String NOMBRE = "CHOCOLATE BUT FOR REAL - PROTEIN 2 LB";
    private static final String FOTO = "https://acdn-us.mitiendanube.com/stores/006/007/424/products/flint-chocolate-480-0.webp";
    private static final String BLOB = "blob:https://www.flint.com.ar/466c0c38-4447-457e-8b66-6e01e1b6bbd9";

    private static Playwright playwright;
    private static Browser browser;

    @BeforeAll
    static void launchChromiumOrSkip() {
        try {
            playwright = Playwright.create();
            browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setArgs(List.of("--no-sandbox")));
        } catch (Exception | LinkageError e) {
            if (playwright != null) playwright.close();
            playwright = null;
            assumeTrue(false, "Chromium cannot be launched here: " + e.getMessage());
        }
    }

    @AfterAll
    static void close() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    private static TiendanubePage flint() {
        return new FlintPage(null, 0, "Flint", "https://www.flint.com.ar/productos/", 0, 1, List.of(), 60);
    }

    private static TiendanubePage base() {
        return new TiendanubePage(null, 0, "x", "https://x.com/productos/", 0, 1);
    }

    private static String tarjeta(String titulo, String src, String jsonLd) {
        return "<div data-product-id='1' data-price='59999'><a href='/productos/a/'" + titulo + "><img src='" + src
                + "' data-src='" + src + "'></a><div class='js-item-name item-name'>Proteína</div>" + jsonLd + "</div>";
    }

    private static String jsonLd(String imagen) {
        return "<script type='application/ld+json'>{\"@type\":\"Product\",\"image\":" + imagen + "}</script>";
    }

    private static JsonNode extraer(TiendanubePage tienda, String html) throws Exception {
        Method m = TiendanubePage.class.getDeclaredMethod("buildExtractorJs");
        m.setAccessible(true);
        try (Page p = browser.newPage()) {
            p.setContent(html);
            JsonNode filas = new ObjectMapper().readTree((String) p.evaluate((String) m.invoke(tienda)));
            assertThat(filas).hasSize(1);
            return filas.get(0);
        }
    }

    @Test
    @DisplayName("the name is the link title, not the rewritten heading; the photo is the JSON-LD one, not the blob")
    void readsTheOriginalNameAndPhoto() throws Exception {
        JsonNode fila = extraer(flint(), tarjeta(" title='" + NOMBRE + "'", BLOB, jsonLd("\"" + FOTO + "\"")));

        assertThat(fila.path("nombre").asText()).isEqualTo(NOMBRE);
        assertThat(fila.path("img").asText()).isEqualTo(FOTO);
    }

    @Test
    @DisplayName("without a link title the visible name is still read")
    void fallsBackToTheVisibleName() throws Exception {
        assertThat(extraer(flint(), tarjeta("", FOTO, "")).path("nombre").asText()).isEqualTo("Proteína");
    }

    @Test
    @DisplayName("every other Tiendanube store keeps reading the visible name and the photo of the card")
    void theBaseIsUnchanged() throws Exception {
        JsonNode fila = extraer(base(), tarjeta(" title='" + NOMBRE + "'", FOTO, jsonLd("\"https://x.com/otra.webp\"")));

        assertThat(fila.path("nombre").asText()).isEqualTo("Proteína");
        assertThat(fila.path("img").asText()).isEqualTo(FOTO);
    }

    @Test
    @DisplayName("a photo injected from another host loses to the JSON-LD one, as a string or a list")
    void theStorePhotoWins() throws Exception {
        String inyectada = "https://otro-host.example/assets/creatina.svg";

        assertThat(extraer(flint(), tarjeta("", inyectada, jsonLd("\"" + FOTO + "\""))).path("img").asText()).isEqualTo(FOTO);
        assertThat(extraer(flint(), tarjeta("", inyectada, jsonLd("[\"" + FOTO + "\"]"))).path("img").asText()).isEqualTo(FOTO);
    }

    @Test
    @DisplayName("without a usable JSON-LD the card photo is kept, and a blob is never a photo")
    void withoutJsonLd() throws Exception {
        String roto = "<script type='application/ld+json'>{roto</script>";

        assertThat(extraer(flint(), tarjeta("", FOTO, "")).path("img").asText()).isEqualTo(FOTO);
        assertThat(extraer(flint(), tarjeta("", FOTO, roto)).path("img").asText()).isEqualTo(FOTO);
        assertThat(extraer(flint(), tarjeta("", FOTO, jsonLd("{\"url\":\"x\"}"))).path("img").asText()).isEqualTo(FOTO);
        assertThat(extraer(flint(), tarjeta("", BLOB, "")).path("img").asText()).isEmpty();
        assertThat(extraer(base(), tarjeta("", BLOB, "")).path("img").asText()).isEmpty();
    }
}

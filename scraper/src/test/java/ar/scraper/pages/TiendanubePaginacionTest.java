package ar.scraper.pages;

import ar.scraper.model.Product;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Route;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@DisplayName("TiendanubePage — a pager whose first link is the previous page never sends the scrape backwards")
class TiendanubePaginacionTest {

    private static final String BASE = "https://tienda.example/productos/";
    private static final Pattern NUMERO = Pattern.compile("page[=/](\\d+)");
    private static final int PAGINAS = 5;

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

    private static void servir(Route route, List<Integer> pedidas) {
        Matcher m = NUMERO.matcher(route.request().url());
        int n = m.find() ? Integer.parseInt(m.group(1)) : 1;
        pedidas.add(n);
        StringBuilder html = new StringBuilder("<html lang='es'><head><title>t</title></head><body>");
        if (n <= PAGINAS) {
            html.append("<div data-product-id='").append(n).append("' data-price='9000'><a href='/productos/p").append(n)
                    .append("/' title='Remera ").append(n).append("'>Remera ").append(n).append("</a></div><div class='pagination'>");
            if (n > 1) html.append("<a href='/productos/page/").append(n - 1).append("/'>Anterior</a>");
            if (n < PAGINAS) html.append("<a href='/productos/page/").append(n + 1).append("/'>Siguiente</a>");
            html.append("</div>");
        }
        route.fulfill(new Route.FulfillOptions().setContentType("text/html").setBody(html.append("</body></html>").toString()));
    }

    @Test
    @DisplayName("every page is read once, in order, and the scrape stops after two empty ones")
    void readsEveryPageOnce() {
        List<Integer> pedidas = new ArrayList<>();
        try (Page page = browser.newPage()) {
            page.route("https://tienda.example/**", route -> servir(route, pedidas));
            TiendanubePage tienda = new TiendanubePage(page, 5000, "Tienda", BASE, 0, 1_000_000, List.of(), 12) {
                @Override
                protected void esperarListado() {
                    page.waitForLoadState();
                }
            };

            assertThat(tienda.scrapeJs(BASE)).extracting(Product::nombre)
                    .containsExactly("Remera 1", "Remera 2", "Remera 3", "Remera 4", "Remera 5");
        }
        assertThat(pedidas).containsExactly(1, 2, 3, 4, 5, 6, 7);
    }
}

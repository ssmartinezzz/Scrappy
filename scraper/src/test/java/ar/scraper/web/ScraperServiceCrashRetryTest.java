package ar.scraper.web;

import ar.scraper.model.ScrapeResult;
import ar.scraper.scrapers.BrowserCrashedException;
import com.microsoft.playwright.PlaywrightException;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping")
@Feature("Browser crash")
@DisplayName("ScraperService.withRetry — browser crash")
class ScraperServiceCrashRetryTest {

    private static BrowserCrashedException crash() {
        return new BrowserCrashedException("Maximus", new PlaywrightException(
                "Target page, context or browser has been closed"));
    }

    @Test
    @DisplayName("a crash on the first attempt is retried and the second attempt's products are returned")
    void crashThenSuccess() throws Exception {
        AtomicInteger intentos = new AtomicInteger();

        ScrapeResult r = ScraperService.withRetry(() -> {
            if (intentos.incrementAndGet() == 1) throw crash();
            return new ScrapeResult("Maximus", List.of(), null, 5);
        }, 3, 0, () -> false);

        assertThat(intentos).hasValue(2);
        assertThat(r.sitio()).isEqualTo("Maximus");
        assertThat(r.error()).isNull();
    }

    @Test
    @DisplayName("a crash on every attempt ends in an error result that still names the site")
    void crashEveryTime() throws Exception {
        AtomicInteger intentos = new AtomicInteger();

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            throw crash();
        }, 3, 0, () -> false);

        assertThat(intentos).hasValue(3);
        assertThat(r.sitio()).isEqualTo("Maximus");
        assertThat(r.error()).contains("has been closed");
        assertThat(r.productos()).isEmpty();
    }

    @Test
    @DisplayName("a crash caused by a cancel is never retried")
    void cancelledCrashIsNotRetried() throws Exception {
        AtomicInteger intentos = new AtomicInteger();
        AtomicBoolean cancelado = new AtomicBoolean();

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            cancelado.set(true);
            throw crash();
        }, 3, 0, cancelado::get);

        assertThat(intentos).hasValue(1);
        assertThat(r.error()).isNotBlank();
    }

    @Test
    @DisplayName("an ordinary site error comes back as a result, so nothing is retried")
    void ordinarySiteErrorIsNotRetried() throws Exception {
        AtomicInteger intentos = new AtomicInteger();

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            return new ScrapeResult("Venex", List.of(), "bloqueado por la tienda (HTTP 403)", 5);
        }, 3, 0, () -> false);

        assertThat(intentos).hasValue(1);
        assertThat(r.error()).contains("bloqueado por la tienda");
    }
}

package ar.scraper.web;

import ar.scraper.model.ScrapeResult;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping")
@Feature("Cancellation")
@Story("withRetry stops retrying once the run is cancelled")
@DisplayName("ScraperService.withRetry — under cancellation")
class ScraperServiceCancelRetryTest {

    private static ScrapeResult falla() throws Exception {
        throw new IllegalStateException("el browser se cerró desde afuera");
    }

    @Test
    @DisplayName("a cancellation between attempts stops the retries dead")
    void cancellingStopsTheRetries() throws Exception {
        AtomicInteger intentos = new AtomicInteger(0);
        AtomicBoolean cancelado = new AtomicBoolean(false);

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            cancelado.set(true);
            return falla();
        }, 3, 0, cancelado::get);

        assertThat(intentos)
                .as("each further attempt would create another Playwright, so a "
                    + "cancellation that retries is a cancellation that spawns browsers")
                .hasValue(1);
        assertThat(r.productos()).isEmpty();
    }

    @Test
    @DisplayName("an already-cancelled run never starts the task at all")
    void anAlreadyCancelledRunNeverRuns() throws Exception {
        AtomicInteger intentos = new AtomicInteger(0);

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            return new ScrapeResult("x", List.of(), null, 0);
        }, 3, 0, () -> true);

        assertThat(intentos)
                .as("a site whose turn comes after the cancel must not launch a browser")
                .hasValue(0);
        assertThat(r.productos()).isEmpty();
    }

    @Test
    @DisplayName("without a cancellation the retries behave exactly as before")
    void withoutCancellationNothingChanges() throws Exception {
        AtomicInteger intentos = new AtomicInteger(0);

        ScrapeResult r = ScraperService.withRetry(() -> {
            intentos.incrementAndGet();
            return falla();
        }, 3, 0, () -> false);

        assertThat(intentos).as("three attempts, like the existing 3-arg overload").hasValue(3);
        assertThat(r.error()).isNotBlank();
    }
}

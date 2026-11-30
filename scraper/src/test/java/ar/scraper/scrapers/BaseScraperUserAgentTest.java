package ar.scraper.scrapers;

import ar.scraper.config.ScraperConfig;
import ar.scraper.model.ScrapeResult;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("Scraping Engine")
@Feature("Stealth / Anti-bot")
@DisplayName("BaseScraper — default user agent and browser crash signalling")
class BaseScraperUserAgentTest {

    @Test
    void linuxUserAgentFollowsTheBrowserMajor() {
        assertThat(BaseScraper.userAgentPorDefecto("151.0.7922.34", "Linux"))
                .isEqualTo("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/151.0.0.0 Safari/537.36");
    }

    @Test
    void windowsAndMacPlatformTokens() {
        assertThat(BaseScraper.userAgentPorDefecto("151.0.1.2", "Windows 11"))
                .contains("(Windows NT 10.0; Win64; x64)").contains("Chrome/151.0.0.0");
        assertThat(BaseScraper.userAgentPorDefecto("151.0.1.2", "Mac OS X"))
                .contains("(Macintosh; Intel Mac OS X 10_15_7)");
    }

    @Test
    void blankOrOddVersionFallsBackToAWellFormedUserAgent() {
        for (String version : new String[]{null, "", "  ", "abc", ".5"}) {
            assertThat(BaseScraper.userAgentPorDefecto(version, null))
                    .as("version=%s", version)
                    .matches("Mozilla/5\\.0 \\(X11; Linux x86_64\\) AppleWebKit/537\\.36 \\(KHTML, like Gecko\\) "
                            + "Chrome/\\d+\\.0\\.0\\.0 Safari/537\\.36");
        }
    }

    @Test
    void onlyDeadBrowserErrorsCountAsACrash() {
        assertThat(BaseScraper.esCaidaDelNavegador(new PlaywrightException(
                "Target page, context or browser has been closed"))).isTrue();
        assertThat(BaseScraper.esCaidaDelNavegador(new PlaywrightException("Navigation failed: net::ERR_ABORTED")))
                .isFalse();
        assertThat(BaseScraper.esCaidaDelNavegador(new IllegalStateException("browser has been closed"))).isFalse();
        assertThat(BaseScraper.esCaidaDelNavegador(null)).isFalse();
    }

    @Test
    void aCrashDuringTheAttemptPropagatesAndOrdinaryErrorsDoNot() {
        ScraperConfig config = mock(ScraperConfig.class);
        BaseScraper scraper = new BaseScraper(config, "Maximus", "https://maximus.example", List.of(),
                (page, ctx) -> null, () -> "http://127.0.0.1:1");

        assertThatThrownBy(() -> scraper.ejecutar(launching(new PlaywrightException(
                "Target page, context or browser has been closed"))))
                .isInstanceOfSatisfying(BrowserCrashedException.class, e -> {
                    assertThat(e.sitio()).isEqualTo("Maximus");
                    assertThat(e.getMessage()).contains("has been closed");
                });

        ScrapeResult plain = scraper.ejecutar(launching(new IllegalStateException("HTTP 403")));
        assertThat(plain.sitio()).isEqualTo("Maximus");
        assertThat(plain.error()).isEqualTo("HTTP 403");
    }

    private static Playwright launching(RuntimeException failure) {
        Playwright pw = mock(Playwright.class);
        BrowserType type = mock(BrowserType.class);
        when(pw.chromium()).thenReturn(type);
        when(type.launch(any())).thenThrow(failure);
        return pw;
    }
}

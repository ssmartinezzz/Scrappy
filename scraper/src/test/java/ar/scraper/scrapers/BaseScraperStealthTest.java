package ar.scraper.scrapers;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping Engine")
@Feature("Stealth / Anti-bot")
@DisplayName("BaseScraper — stealth init script fingerprint spoofing")
class BaseScraperStealthTest {

    @Test
    void stealthScriptContainsWebdriverOverride() {
        assertThat(BaseScraper.STEALTH_INIT_SCRIPT).contains("navigator.webdriver");
    }

    @Test
    void stealthScriptContainsPluginsOverride() {
        assertThat(BaseScraper.STEALTH_INIT_SCRIPT).contains("navigator.plugins");
    }

    @Test
    void stealthScriptContainsLanguagesOverride() {
        assertThat(BaseScraper.STEALTH_INIT_SCRIPT).contains("navigator.languages");
    }

    @Test
    void stealthScriptContainsChromeOverride() {
        assertThat(BaseScraper.STEALTH_INIT_SCRIPT).contains("window.chrome");
    }
}

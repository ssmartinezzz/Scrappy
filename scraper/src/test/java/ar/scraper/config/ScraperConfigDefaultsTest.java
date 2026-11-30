package ar.scraper.config;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ScraperConfigDefaultsTest {

    private static ScraperConfig with(String... kv) {
        Properties p = new Properties();
        for (int i = 0; i < kv.length; i += 2) p.setProperty(kv[i], kv[i + 1]);
        return new ScraperConfig(p);
    }

    @Test
    void defaultsWhenNothingIsConfigured() {
        ScraperConfig c = with();
        assertThat(c.getPrecioMaximo()).isEqualTo(5_000_000d);
        assertThat(c.getPrecioMinimo()).isZero();
        assertThat(c.getMoneda()).isEqualTo("ARS");
        assertThat(c.getThreadsParalelos()).isEqualTo(8);
        assertThat(c.getTimeoutMs()).isEqualTo(30_000);
        assertThat(c.isHeadless()).isTrue();
    }

    @Test
    void configuredValuesWin() {
        ScraperConfig c = with("precio.maximo", "900.5", "precio.minimo", "12", "moneda", "USD",
                "threads.paralelos", "3", "timeout.ms", "1234", "headless", "false");
        assertThat(c.getPrecioMaximo()).isEqualTo(900.5);
        assertThat(c.getPrecioMinimo()).isEqualTo(12d);
        assertThat(c.getMoneda()).isEqualTo("USD");
        assertThat(c.getThreadsParalelos()).isEqualTo(3);
        assertThat(c.getTimeoutMs()).isEqualTo(1234);
        assertThat(c.isHeadless()).isFalse();
    }

    @Test
    void settersRoundTrip() {
        ScraperConfig c = with();
        c.setPrecioMaximo(77.5);
        c.setPrecioMinimo(3.25);
        assertThat(c.getPrecioMaximo()).isEqualTo(77.5);
        assertThat(c.getPrecioMinimo()).isEqualTo(3.25);
    }

    @Test
    void timeoutGlobalAcceptsOneAndRejectsZero() {
        assertThat(with("timeout.global.min", "1").getTimeoutGlobalMin(null)).isEqualTo(1);
        assertThat(with("timeout.global.min", "0").getTimeoutGlobalMin(null)).isEqualTo(80);
        assertThat(with().getTimeoutGlobalMin(null)).isEqualTo(80);
    }

    @Test
    void noArgAccessorsReadTheProperties() {
        assertThat(with("timeout.global.min", "17").getTimeoutGlobalMin()).isEqualTo(17);
        assertThat(with("promos.sitio.habilitado", "false").isPromosSitioHabilitado()).isFalse();
        assertThat(with("promos.sitio.habilitado", "true").isPromosSitioHabilitado()).isTrue();
    }

    @Test
    void maxPaginasOfOneIsValid() {
        assertThat(with("sitio.harvey.max_paginas", "1").getMaxPaginas("harvey", 60)).isEqualTo(1);
        assertThat(with("sitio.harvey.max_paginas", "0").getMaxPaginas("harvey", 60)).isEqualTo(60);
    }

    @Test
    void extraUrlsAreTrimmedAndBlankEntriesDropped() {
        ScraperConfig c = with("sitio.harvey.url", "https://h.test/", "sitio.harvey.urls_extra",
                " https://a.test/x , ,https://b.test/y,");
        assertThat(c.getSitiosActivos()).singleElement().satisfies(s -> {
            assertThat(s.nombre()).isEqualTo("harvey");
            assertThat(s.extraUrls()).containsExactly("https://a.test/x", "https://b.test/y");
        });
    }

    @Test
    void extraUrlsEmptyWhenMissingOrBlank() {
        assertThat(with("sitio.a.url", "u").getSitiosActivos().get(0).extraUrls()).isEqualTo(List.of());
        assertThat(with("sitio.a.url", "u", "sitio.a.urls_extra", "   ").getSitiosActivos().get(0).extraUrls())
                .isEmpty();
    }
}

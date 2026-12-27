package ar.scraper.web;

import ar.scraper.web.support.Wire;


import ar.scraper.classification.SiteRegistry;
import ar.scraper.config.ScraperConfig;
import ar.scraper.scrape.ScrapeRunPort;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Filtros / Facets")
@Story("Sitios rubro")
@DisplayName("SitiosController — Sitios rubro field")
class SitiosRubroTest {

    private ScraperService service;
    private ScraperConfig config;
    private ScrapeRunPort scrapeRunPort;
    private SitiosController controller;

    @BeforeEach
    void setUp() {
        wireController();

        when(config.getSitiosActivos()).thenReturn(List.of(
                new ScraperConfig.SiteConfig("maximus", "https://www.maximus.com.ar", "tecnologia"),
                new ScraperConfig.SiteConfig("barnes",  "https://barnesindustries.com.ar/productos/", "indumentaria"),
                new ScraperConfig.SiteConfig("easy",    "https://www.easy.com.ar", "indumentaria")
        ));
        when(config.getPrecioMinimo()).thenReturn(0.0);
        when(config.getPrecioMaximo()).thenReturn(300000.0);
        when(config.getMoneda()).thenReturn("ARS");
        when(service.getSitiosExtras()).thenReturn(List.of());
    }

    @Step("Wire SitiosController with mocked collaborators")
    private void wireController() {
        service               = mock(ScraperService.class);
        config                = mock(ScraperConfig.class);
        scrapeRunPort         = mock(ScrapeRunPort.class);

        controller = new SitiosController(service, config, SiteRegistry.forTesting(Map.of(
                "easy", new SiteRegistry.Sitio("Easy", "easy", "vtex", false, null, "config", false, "construccion"))), scrapeRunPort);
    }

    @Test
    void sitiosBaseEntriesAllIncludeRubroField() {
        ResponseEntity<?> resp = controller.getSitios();
        JsonNode body = Wire.data(resp);
        JsonNode base = body.path("base");

        assertThat(base.isArray()).isTrue();
        assertThat(base).isNotEmpty();
        for (JsonNode site : base) {
            assertThat(site.has("rubro"))
                    .as("site %s must have rubro field", site.path("nombre").asText())
                    .isTrue();
            assertThat(site.path("rubro").asText())
                    .as("rubro must be non-empty for %s", site.path("nombre").asText())
                    .isNotBlank();
        }
    }

    @Test
    void maximusSiteHasTecnologiaRubro() {
        ResponseEntity<?> resp = controller.getSitios();
        JsonNode base = Wire.data(resp).path("base");

        JsonNode maximus = null;
        for (JsonNode site : base) {
            if ("maximus".equals(site.path("nombre").asText())) {
                maximus = site;
                break;
            }
        }
        assertThat(maximus).isNotNull();
        assertThat(maximus.path("rubro").asText()).isEqualTo("tecnologia");
    }

    @Test
    void barnesSiteHasIndumentariaRubro() {
        ResponseEntity<?> resp = controller.getSitios();
        JsonNode base = Wire.data(resp).path("base");

        JsonNode barnes = null;
        for (JsonNode site : base) {
            if ("barnes".equals(site.path("nombre").asText())) {
                barnes = site;
                break;
            }
        }
        assertThat(barnes).isNotNull();
        assertThat(barnes.path("rubro").asText()).isEqualTo("indumentaria");
    }

    @Test
    void mixedSiteShowsItsDefaultRubroInsteadOfTheConfigFallback() {
        ResponseEntity<?> resp = controller.getSitios();
        JsonNode base = Wire.data(resp).path("base");

        JsonNode easy = null;
        for (JsonNode site : base) {
            if ("easy".equals(site.path("nombre").asText())) {
                easy = site;
                break;
            }
        }
        assertThat(easy).isNotNull();
        assertThat(easy.path("rubro").asText()).isEqualTo("construccion");
    }

    @Test
    void onlySitesReportedByTheRunHistoryAreMarkedNew() {
        when(scrapeRunPort.sitiosNuevos()).thenReturn(Set.of("easy", "tiendanueva"));
        when(service.getSitiosExtras()).thenReturn(List.of(
                new ScraperService.SitioExtra("Tienda Nueva", "https://tiendanueva.test", "tiendanube"),
                new ScraperService.SitioExtra("Otra", "https://otra.test", "tiendanube")));

        JsonNode data = Wire.data(controller.getSitios());

        assertThat(nuevos(data.path("base"))).containsExactly("easy");
        assertThat(nuevos(data.path("extras"))).containsExactly("Tienda Nueva");
    }

    private static List<String> nuevos(JsonNode sitios) {
        List<String> out = new java.util.ArrayList<>();
        for (JsonNode sitio : sitios) {
            assertThat(sitio.has("nuevo")).isTrue();
            if (sitio.path("nuevo").asBoolean()) out.add(sitio.path("nombre").asText());
        }
        return out;
    }
}

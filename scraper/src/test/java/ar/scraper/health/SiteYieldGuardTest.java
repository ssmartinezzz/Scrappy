package ar.scraper.health;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Scraping Engine")
@Feature("Run health")
@Story("Site yield collapse")
@DisplayName("SiteYieldGuard — detects a site whose yield collapsed against its own history")
class SiteYieldGuardTest {

    private static final Set<String> ALL = Set.of("midway", "barnes", "freres");

    @Test
    void flagsASiteThatDroppedToZeroWhileItPreviouslyHadProducts() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("midway", 800, "barnes", 300),
                Map.of("midway", 0, "barnes", 305),
                Set.of("midway", "barnes"));

        assertThat(alertas).singleElement()
                .satisfies(a -> {
                    assertThat(a.sitio()).isEqualTo("midway");
                    assertThat(a.previo()).isEqualTo(800);
                    assertThat(a.actual()).isZero();
                    assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL);
                });
    }

    @Test
    void flagsAPartialCollapseWhichTheZeroCheckWouldMiss() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("midway", 800),
                Map.of("midway", 12),
                Set.of("midway"));

        assertThat(alertas).singleElement()
                .satisfies(a -> assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_PARCIAL));
    }

    @Test
    void staysQuietForNormalFluctuation() {
        assertThat(SiteYieldGuard.evaluar(
                Map.of("midway", 800),
                Map.of("midway", 730),
                Set.of("midway"))).isEmpty();
    }

    @Test
    void staysQuietWhenAsiteGrows() {
        assertThat(SiteYieldGuard.evaluar(
                Map.of("midway", 800),
                Map.of("midway", 1200),
                Set.of("midway"))).isEmpty();
    }

    @Test
    void ignoresSitesThisRunDidNotScrape() {
        assertThat(SiteYieldGuard.evaluar(
                Map.of("midway", 800, "barnes", 300, "freres", 150),
                Map.of("midway", 790),
                Set.of("midway"))).isEmpty();
    }

    @Test
    void ignoresSitesWithNoPreviousHistory() {
        assertThat(SiteYieldGuard.evaluar(
                Map.of(),
                Map.of("midway", 0),
                Set.of("midway"))).isEmpty();
    }

    @Test
    void ignoresBaselinesTooSmallToBeMeaningful() {
        assertThat(SiteYieldGuard.evaluar(
                Map.of("midway", 4),
                Map.of("midway", 1),
                Set.of("midway"))).isEmpty();
    }

    @Test
    void aSmallBaselineDroppingToZeroStillAlerts() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("forever", 6), Map.of("forever", 0), Set.of("forever"));

        assertThat(alertas).singleElement().satisfies(a ->
                assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL));
    }

    @Test
    void replayOfRun41RaisesSevenAlerts() {
        Map<String, Integer> previo = Map.of("venex", 2779, "fursten", 48, "vcp", 908,
                "freres", 134, "flowin", 10, "baesics", 66, "forever", 6);
        Map<String, Integer> actual = Map.of("venex", 0, "fursten", 0, "vcp", 0,
                "freres", 0, "flowin", 0, "baesics", 0, "forever", 0);

        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(previo, actual, previo.keySet());

        assertThat(alertas).hasSize(7)
                .allSatisfy(a -> assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL));
    }

    @Test
    void reportsEverySiteThatCollapsedNotJustTheFirst() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("midway", 800, "barnes", 300, "freres", 150),
                Map.of("midway", 0, "barnes", 20, "freres", 148),
                ALL);

        assertThat(alertas).extracting(SiteYieldGuard.Alerta::sitio)
                .containsExactlyInAnyOrder("midway", "barnes");
    }

    @Test
    void toleratesNullMapsRatherThanBlowingUpTheRun() {
        assertThat(SiteYieldGuard.evaluar(null, Map.of("midway", 0), Set.of("midway"))).isEmpty();
        assertThat(SiteYieldGuard.evaluar(Map.of("midway", 800), null, Set.of("midway"))).isEmpty();
        assertThat(SiteYieldGuard.evaluar(Map.of("midway", 800), Map.of("midway", 0), null)).isEmpty();
    }

    @Test
    void messageNamesTheSiteAndBothCountsSoTheLogIsActionable() {
        SiteYieldGuard.Alerta a = SiteYieldGuard.evaluar(
                Map.of("midway", 800), Map.of("midway", 12), Set.of("midway")).get(0);

        assertThat(a.mensaje()).contains("midway").contains("800").contains("12");
    }

    @Test
    void alertsAreAddedToThePerSiteErrorMap() {
        Map<String, String> errores = SiteYieldGuard.fusionarEnErrores(
                Map.of(),
                SiteYieldGuard.evaluar(Map.of("midway", 800), Map.of("midway", 0), Set.of("midway")));

        assertThat(errores).containsOnlyKeys("midway");
        assertThat(errores.get("midway")).contains("800");
    }

    @Test
    void aRealScrapeErrorIsNotOverwrittenByAYieldAlert() {
        Map<String, String> errores = SiteYieldGuard.fusionarEnErrores(
                Map.of("midway", "TimeoutError: navigation"),
                SiteYieldGuard.evaluar(Map.of("midway", 800), Map.of("midway", 0), Set.of("midway")));

        assertThat(errores.get("midway")).isEqualTo("TimeoutError: navigation");
    }

    @Test
    void mergingIntoAnEmptyAlertListLeavesTheMapUntouched() {
        Map<String, String> original = Map.of("barnes", "boom");

        assertThat(SiteYieldGuard.fusionarEnErrores(original, List.of())).isEqualTo(original);
    }

    @Test
    void mergingToleratesNulls() {
        assertThat(SiteYieldGuard.fusionarEnErrores(null, List.of())).isEmpty();
        assertThat(SiteYieldGuard.fusionarEnErrores(Map.of("a", "b"), null))
                .containsEntry("a", "b");
    }

    @Test
    void aSiteBlockedByTheStoreIsReportedAsABlockNotABrokenScraper() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("allbirds", 300), Map.of("allbirds", 0), Set.of("allbirds"),
                Map.of("allbirds", "paginación cortada en p1: bloqueado por la tienda (HTTP 403)"));

        assertThat(alertas).singleElement().satisfies(a -> {
            assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.BLOQUEO);
            assertThat(a.mensaje()).isEqualTo(
                    "allbirds bloqueado por la tienda (HTTP 403); sin productos esta corrida.")
                    .doesNotContain("Probable scraper roto");
        });
    }

    @Test
    void aThrottledSiteNamesTheHttp429() {
        SiteYieldGuard.Alerta a = SiteYieldGuard.evaluar(
                Map.of("venex", 2779), Map.of("venex", 0), Set.of("venex"),
                Map.of("venex", "catálogo cortado en inicio: bloqueado por la tienda (HTTP 429)")).get(0);

        assertThat(a.mensaje()).contains("venex").contains("HTTP 429");
    }

    @Test
    void aNonBlockErrorKeepsTheBrokenScraperWording() {
        List<SiteYieldGuard.Alerta> alertas = SiteYieldGuard.evaluar(
                Map.of("midway", 800), Map.of("midway", 0), Set.of("midway"),
                Map.of("midway", "paginación cortada en p1: HTTP 500"));

        assertThat(alertas).singleElement().satisfies(a -> {
            assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL);
            assertThat(a.mensaje()).contains("Probable scraper roto");
        });
    }

    @Test
    void anEmptyOrNullErrorMapBehavesAsBefore() {
        assertThat(SiteYieldGuard.evaluar(Map.of("midway", 800), Map.of("midway", 0), Set.of("midway"), null))
                .singleElement().satisfies(a ->
                        assertThat(a.severidad()).isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL));
    }

    @Test
    void statusDeBloqueoOnlyMatchesTheStoreRefusals() {
        assertThat(SiteYieldGuard.statusDeBloqueo("x: HTTP 403")).isEqualTo("403");
        assertThat(SiteYieldGuard.statusDeBloqueo("HTTP 429 en https://a")).isEqualTo("429");
        assertThat(SiteYieldGuard.statusDeBloqueo("HTTP 4030")).isNull();
        assertThat(SiteYieldGuard.statusDeBloqueo("HTTP 404")).isNull();
        assertThat(SiteYieldGuard.statusDeBloqueo(null)).isNull();
    }
}

package ar.scraper.health;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SiteYieldGuardEdgesTest {

    private static List<SiteYieldGuard.Alerta> eval(int antes, int ahora) {
        return SiteYieldGuard.evaluar(Map.of("s", antes), Map.of("s", ahora), Set.of("s"));
    }

    @Test
    void partialDropNeedsTheMinimumBaselineAndLessThanHalf() {
        assertThat(eval(20, 9)).singleElement().extracting(SiteYieldGuard.Alerta::severidad)
                .isEqualTo(SiteYieldGuard.Severidad.CAIDA_PARCIAL);
        assertThat(eval(20, 10)).as("exactly half is not a drop").isEmpty();
        assertThat(eval(19, 1)).as("below the baseline minimum").isEmpty();
    }

    @Test
    void emptyFromAnyPositiveBaselineIsATotalDrop() {
        assertThat(eval(1, 0)).singleElement().extracting(SiteYieldGuard.Alerta::severidad)
                .isEqualTo(SiteYieldGuard.Severidad.CAIDA_TOTAL);
        assertThat(eval(0, 0)).isEmpty();
    }

    @Test
    void alertsComeOutSortedBySite() {
        Set<String> sitios = new LinkedHashSet<>(List.of("zeta", "alfa", "medio"));
        var alertas = SiteYieldGuard.evaluar(Map.of("zeta", 5, "alfa", 5, "medio", 5),
                Map.of("zeta", 0, "alfa", 0, "medio", 0), sitios);

        assertThat(alertas).extracting(SiteYieldGuard.Alerta::sitio).containsExactly("alfa", "medio", "zeta");
    }

    @Test
    void partialMessageShowsTheRetainedPercentage() {
        var a = new SiteYieldGuard.Alerta("s", 40, 10, SiteYieldGuard.Severidad.CAIDA_PARCIAL);
        assertThat(a.mensaje()).isEqualTo("s devolvió 10 productos contra 40 de la corrida anterior (25%).");
    }
}

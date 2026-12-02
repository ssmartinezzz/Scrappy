package ar.scraper.security;

import ar.scraper.security.ApiRoutePolicy.Access;
import ar.scraper.security.LiveRoutes.Ruta;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Security")
@Feature("Authorization matrix")
@Story("No live mapping falls through to denyAll()")
@DisplayName("ApiRoutePolicy — coverage")
class RouteCoverageTest {

    @Test
    @DisplayName("every mapping the application registers resolves to an explicit rule")
    void everyLiveMappingIsCovered() {
        List<Ruta> rutas = rutasDeLaAplicacion();
        List<String> sinRegla = new ArrayList<>();

        for (Ruta ruta : rutas) {
            if (ApiRoutePolicy.resolver(ruta.metodo(), concretar(ruta.path())) == null) {
                sinRegla.add(ruta.metodo() + " " + ruta.path());
            }
        }

        assertThat(sinRegla)
                .as("a mapping with no rule is refused by denyAll() — which is the safe direction, "
                        + "but it means a working feature broke and nobody meant it to")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan finds real routes — an empty sweep would prove nothing")
    void theScanIsNotVacuous() {
        assertThat(rutasDeLaAplicacion())
                .as("if this scan silently returned nothing, the assertion above would pass for free")
                .hasSizeGreaterThan(40);
    }

    @Test
    @DisplayName("the permit list is exactly the eight unauthenticated entry points")
    void thePermitListIsExactlyWhatWeExpect() {
        Set<String> permitidas = new LinkedHashSet<>();
        for (var fila : ApiRoutePolicy.TABLE) {
            if (fila.access() == Access.PERMIT) {
                fila.patterns().forEach(p -> permitidas.add(
                        (fila.cualquierMetodo() ? "ANY" : fila.methods()) + " " + p));
            }
        }

        assertThat(permitidas)
                .as("the permit list is the attack surface that needs no credential at all — "
                        + "it should be short enough to read, and any growth should be deliberate")
                .hasSize(8)
                .contains("[GET] /api/openapi.yaml")
                .anyMatch(p -> p.endsWith("/api/notificaciones/baja/*"));
    }

    @Test
    @DisplayName("GET /api/status is gated, deliberately not permitted")
    void statusIsGatedLikeEverythingElse() {
        assertThat(ApiRoutePolicy.resolver(HttpMethod.GET, "/api/status"))
                .as("a settled decision: it reports what the scraper is doing, which is not "
                        + "public information just because it is cheap to serve")
                .isEqualTo(Access.AUTHENTICATED);
    }

    @Test
    @DisplayName("every live /api/usuarios mapping resolves to ADMIN")
    void everyUserAdminMappingIsAdminOnly() {
        List<Ruta> deUsuarios = rutasDeLaAplicacion().stream()
                .filter(r -> r.path().startsWith("/api/usuarios"))
                .toList();

        assertThat(deUsuarios)
                .as("the administration surface exists now")
                .isNotEmpty();

        for (Ruta ruta : deUsuarios) {
            assertThat(ApiRoutePolicy.resolver(ruta.metodo(), concretar(ruta.path())))
                    .as("%s %s must be ADMIN — an ungated one lets anybody mint themselves an "
                            + "ADMIN account, which is strictly worse than not having the feature",
                            ruta.metodo(), ruta.path())
                    .isEqualTo(Access.ADMIN);
        }
    }

    @Test
    @DisplayName("3.1 — GET /api/auth/me resolves to AUTHENTICATED, not denyAll()")
    void meIsAuthenticatedNotBandA() {
        assertThat(ApiRoutePolicy.resolver(HttpMethod.GET, "/api/auth/me"))
                .as("no /api/auth/** wildcard and no catch-all exist — without its own row this "
                        + "falls through to denyAll() and 403s every caller, including a valid one")
                .isEqualTo(Access.AUTHENTICATED);
    }

    @Test
    @DisplayName("3.1 — the real mapping for GET /api/auth/me is covered by the scan")
    void meMappingIsFoundByTheScan() {
        assertThat(rutasDeLaAplicacion())
                .as("if the reflection scan cannot even see the route, the row above proves nothing")
                .contains(new Ruta(HttpMethod.GET, "/api/auth/me"));
    }

    @Test
    @DisplayName("no route referencing the deleted favourites re-scrape survives anywhere")
    void theDeletedRescrapeIsGoneFromBothSides() {
        assertThat(rutasDeLaAplicacion()).noneMatch(r -> r.path().contains("rescrape"));
        assertThat(ApiRoutePolicy.TABLE)
                .as("a rule for an endpoint that no longer exists is dead policy that reads as live")
                .noneMatch(f -> f.patterns().stream().anyMatch(p -> p.contains("rescrape")));
    }

    private static List<Ruta> rutasDeLaAplicacion() {
        return LiveRoutes.todas();
    }

    private static String concretar(String path) {
        return LiveRoutes.concretar(path);
    }
}

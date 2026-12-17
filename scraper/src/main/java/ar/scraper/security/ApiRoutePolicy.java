package ar.scraper.security;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ApiRoutePolicy {

    private ApiRoutePolicy() {
    }

    public enum Access {
        PERMIT,
        AUTHENTICATED,
        ADMIN
    }

    public record RoutePolicy(Set<HttpMethod> methods, List<String> patterns, Access access, String nota) {

        public RoutePolicy(Set<HttpMethod> methods, List<String> patterns, Access access) {
            this(methods, patterns, access, null);
        }

        public boolean cualquierMetodo() {
            return methods.isEmpty();
        }
    }

    private static final Set<HttpMethod> CUALQUIERA = Set.of();

    public static final List<RoutePolicy> TABLE = List.of(

            new RoutePolicy(Set.of(HttpMethod.OPTIONS), List.of("/**"), Access.PERMIT,
                    "CORS preflight"),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/auth/login"), Access.PERMIT),
            new RoutePolicy(Set.of(HttpMethod.POST, HttpMethod.DELETE),
                    List.of("/api/auth/refresh"), Access.PERMIT),
            new RoutePolicy(Set.of(HttpMethod.POST),
                    List.of("/api/auth/password-reset/request"), Access.PERMIT),
            new RoutePolicy(Set.of(HttpMethod.POST),
                    List.of("/api/auth/password-reset/confirm"), Access.PERMIT),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.POST),
                    List.of("/api/notificaciones/baja/*"), Access.PERMIT,
                    "RFC 8058 one-click unsubscribe — the signed token is the credential"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/"), Access.PERMIT,
                    "RootController — liveness"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/openapi.yaml"), Access.PERMIT,
                    "the contract itself, filtered down to PERMIT + AUTHENTICATED at serve time"),

            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/ml/estado"), Access.AUTHENTICATED,
                    "carve-out: precede /api/ml/**"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/ml/resultado"), Access.AUTHENTICATED,
                    "carve-out: precede /api/ml/**"),

            new RoutePolicy(CUALQUIERA, List.of("/api/usuarios", "/api/usuarios/**"), Access.ADMIN,
                    "row ships before the routes — D10"),
            new RoutePolicy(CUALQUIERA, List.of("/api/agent/**"), Access.ADMIN,
                    "the whole LLM catalog agent, chat and apply alike"),
            new RoutePolicy(CUALQUIERA, List.of("/api/cron", "/api/cron/**"), Access.ADMIN,
                    "reads too: the schedule is operational configuration"),
            new RoutePolicy(CUALQUIERA, List.of("/api/ml/**"), Access.ADMIN,
                    "mutations; the two reads were matched above"),
            new RoutePolicy(CUALQUIERA, List.of("/api/db/**"), Access.ADMIN,
                    "includes GET /api/db/export — a bulk-exfiltration read, not a benign one"),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/scrape"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/scrape/cancel"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.GET),  List.of("/api/scrape/interrupted"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.GET),  List.of("/api/scrape/last-run/failed"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/scrape/resume"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/scrape/discard"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.PUT), List.of("/api/config"), Access.ADMIN),
            new RoutePolicy(Set.of(HttpMethod.POST), List.of("/api/notificaciones/correo-prueba"), Access.ADMIN,
                    "sends a real mail, possibly to an address the caller picks"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/notificaciones/smtp"), Access.ADMIN,
                    "mail server settings (host, port, masked sender); never the secrets"),
            new RoutePolicy(Set.of(HttpMethod.POST, HttpMethod.DELETE),
                    List.of("/api/sitios", "/api/sitios/**"), Access.ADMIN,
                    "GET /api/sitios is not matched here — method specificity, no carve-out needed"),
            new RoutePolicy(Set.of(HttpMethod.DELETE), List.of("/api/data"), Access.ADMIN,
                    "soft-deletes a catalogue product — shared data, not personal. INFERRED"),
            new RoutePolicy(Set.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE),
                    List.of("/api/financiacion/presets", "/api/financiacion/presets/**"), Access.ADMIN,
                    "one `activo` flag changes everyone's calculation — shared config. INFERRED"),

            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/auth/me"), Access.AUTHENTICATED,
                    "deliberately NOT Band A — answering 'who am I' to an anonymous caller is an oracle"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/status"), Access.AUTHENTICATED,
                    "gated like everything else — deliberately not on the permit list"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/events"), Access.AUTHENTICATED,
                    "SSE status stream; cron_execution changes are filtered to ADMIN inside"),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/data", "/api/facets", "/api/csv", "/api/producto/**", "/api/promos"),
                    Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/tendencias", "/api/historial", "/api/mercado", "/api/mercado/precio"),
                    Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/grupos", "/api/buscar-externo"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/mejores", "/api/mejores/picks", "/api/marcas-browser"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/indices", "/api/recomendacion"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/financiacion/presets"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/sitios"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET),
                    List.of("/api/outfits", "/api/outfits/builder", "/api/suplementos/**"),
                    Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/pcs/builder"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PATCH, HttpMethod.DELETE),
                    List.of("/api/outfits/save", "/api/outfits/saved", "/api/outfits/saved/**"),
                    Access.AUTHENTICATED, "own rows only — scoped in slice 8"),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PATCH, HttpMethod.DELETE),
                    List.of("/api/pcs/save", "/api/pcs/saved", "/api/pcs/saved/**"),
                    Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.PUT),
                    List.of("/api/pcs/preferencia"), Access.AUTHENTICATED, "own row only"),
            new RoutePolicy(Set.of(HttpMethod.POST, HttpMethod.DELETE),
                    List.of("/api/outfits/feedback"), Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.GET), List.of("/api/recomendados"), Access.AUTHENTICATED),
            new RoutePolicy(Set.of(HttpMethod.POST),
                    List.of("/api/recomendados/feedback"), Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.POST),
                    List.of("/api/recomendados/eventos"), Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.POST, HttpMethod.DELETE),
                    List.of("/api/recomendados/dismiss-categoria"), Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.DELETE),
                    List.of("/api/favoritos"), Access.AUTHENTICATED, "own rows only"),
            new RoutePolicy(Set.of(HttpMethod.GET, HttpMethod.PUT),
                    List.of("/api/notificaciones/preferencia"), Access.AUTHENTICATED,
                    "own flag only; the subject comes from the token, never from the request")

    );

    private static final PathPatternParser PARSER = new PathPatternParser();
    private static final Map<String, PathPattern> COMPILADOS = new LinkedHashMap<>();

    static {
        for (RoutePolicy row : TABLE) {
            for (String patron : row.patterns()) {
                COMPILADOS.computeIfAbsent(patron, PARSER::parse);
            }
        }
    }

    public static Access resolver(HttpMethod metodo, String path) {
        PathContainer contenedor = PathContainer.parsePath(path);
        for (RoutePolicy row : TABLE) {
            if (!row.cualquierMetodo() && !row.methods().contains(metodo)) {
                continue;
            }
            for (String patron : row.patterns()) {
                if (COMPILADOS.get(patron).matches(contenedor)) {
                    return row.access();
                }
            }
        }
        return null;
    }

    public static boolean coincide(String patron, String path) {
        return COMPILADOS.computeIfAbsent(patron, PARSER::parse)
                .matches(PathContainer.parsePath(path));
    }
}

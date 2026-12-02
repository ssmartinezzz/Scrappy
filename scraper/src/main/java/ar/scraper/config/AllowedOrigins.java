package ar.scraper.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class AllowedOrigins {

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    private List<String> origenes;

    @PostConstruct
    void inicializar() {
        origenes = parsear(allowedOrigins);
        validar(origenes);
    }

    public List<String> comoLista() {
        return origenes;
    }

    public String[] comoArray() {
        return origenes.toArray(new String[0]);
    }

    public boolean esPermitido(String origin) {
        return origin != null && origenes.contains(origin);
    }

    public static List<String> parsear(String raw) {
        if (raw == null) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public static void validar(List<String> origenes) {
        if (origenes.isEmpty()) {
            throw new IllegalStateException(
                    "APP_CORS_ALLOWED_ORIGINS está vacía. El endpoint de refresco usa CORS con "
                            + "credenciales, que exige una lista de orígenes exacta.");
        }
        for (String origin : origenes) {
            if ("*".equals(origin)) {
                throw new IllegalStateException(
                        "APP_CORS_ALLOWED_ORIGINS no puede ser '*': el endpoint de refresco usa CORS "
                                + "con credenciales, y el comodín está prohibido ahí. Poné la lista "
                                + "exacta de orígenes del frontend.");
            }
        }
    }
}

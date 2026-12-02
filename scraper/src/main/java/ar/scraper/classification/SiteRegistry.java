package ar.scraper.classification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public final class SiteRegistry {

    private static final Logger LOG = LoggerFactory.getLogger(SiteRegistry.class);

    private static final String ABSTENCION_PLATAFORMA = "tiendanube";

    public record Sitio(String nombre, String sitioKey, String plataforma,
                         boolean esPremium, String rubroForzado, String origen,
                         boolean monomarca, String rubroPorDefecto) {

        public Sitio(String nombre, String sitioKey, String plataforma,
                     boolean esPremium, String rubroForzado, String origen,
                     boolean monomarca) {
            this(nombre, sitioKey, plataforma, esPremium, rubroForzado, origen, monomarca, null);
        }

        public Sitio(String nombre, String sitioKey, String plataforma,
                     boolean esPremium, String rubroForzado, String origen) {
            this(nombre, sitioKey, plataforma, esPremium, rubroForzado, origen, false, null);
        }
    }

    private final SiteSource source;
    private volatile Map<String, Sitio> porSitioKey = Map.of();

    public SiteRegistry(SiteSource source) {
        this.source = source;
        reload();
    }

    public static SiteRegistry forTesting(Map<String, Sitio> seed) {
        Map<String, Sitio> copia = Map.copyOf(seed);
        return new SiteRegistry(() -> copia);
    }

    public void reload() {
        try {
            this.porSitioKey = Map.copyOf(source.cargar());
        } catch (RuntimeException e) {
            LOG.warn("[SiteRegistry] Error cargando sitio: {}", e.getMessage());
        }
    }

    public Sitio porKey(String sitioKey) {
        Sitio found = porSitioKey.get(sitioKey);
        if (found != null) return found;
        return new Sitio(sitioKey, sitioKey, ABSTENCION_PLATAFORMA, false, null, "historico", false, null);
    }

    public String nombreVisible(String sitioKey, String fallback) {
        Sitio found = porSitioKey.get(sitioKey);
        return found != null ? found.nombre() : fallback;
    }

    public String plataforma(String sitioKey) {
        return porKey(sitioKey).plataforma();
    }

    public boolean esPremium(String sitioKey) {
        return porKey(sitioKey).esPremium();
    }

    public String rubroForzado(String sitioKey) {
        return porKey(sitioKey).rubroForzado();
    }

    public String rubroPorDefecto(String sitioKey) {
        return porKey(sitioKey).rubroPorDefecto();
    }

    public boolean esMonomarca(String sitioKey) {
        return porKey(sitioKey).monomarca();
    }
}

package ar.scraper.pages;

import org.apache.commons.lang3.StringUtils;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.Arrays;

public final class TiendanubeUrl {

    static final Set<String> PARAMS_DE_ORIGEN = Set.of("entry_path", "entry_category_id");

    private TiendanubeUrl() {
    }

    public static String canonica(String url) {
        if (StringUtils.isBlank(url)) return url;
        int hash = url.indexOf('#');
        String fragmento = hash < 0 ? "" : url.substring(hash);
        String cabeza = hash < 0 ? url : url.substring(0, hash);
        int q = cabeza.indexOf('?');
        if (q < 0) return url;

        String[] segmentos = cabeza.substring(q + 1).split("&", -1);
        if (Arrays.stream(segmentos).noneMatch(TiendanubeUrl::esDeOrigen)) return url;

        String query = Arrays.stream(segmentos).filter(s -> !esDeOrigen(s)).collect(Collectors.joining("&"));
        return cabeza.substring(0, q) + (query.isEmpty() ? "" : "?" + query) + fragmento;
    }

    private static boolean esDeOrigen(String segmento) {
        return PARAMS_DE_ORIGEN.contains(StringUtils.substringBefore(segmento, "="));
    }
}

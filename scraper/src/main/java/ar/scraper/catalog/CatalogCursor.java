package ar.scraper.catalog;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public record CatalogCursor(int rank, double precio, String url) {

    public CatalogCursor(double precio, String url) {
        this(0, precio, url);
    }

    public static boolean admite(String orden) {
        return "precio_asc".equals(orden) || "precio_desc".equals(orden);
    }

    public String codificar() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((rank + "|" + Double.toString(precio) + "|" + url).getBytes(StandardCharsets.UTF_8));
    }

    public static CatalogCursor decodificar(String cursor) {
        String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
        CatalogCursor actual = conRank(raw);
        return actual != null ? actual : legado(raw);
    }

    private static CatalogCursor conRank(String raw) {
        int primera = raw.indexOf('|');
        if (primera != 1 || (raw.charAt(0) != '0' && raw.charAt(0) != '1')) return null;
        int segunda = raw.indexOf('|', primera + 1);
        if (segunda < 0 || segunda == raw.length() - 1) return null;
        try {
            double precio = Double.parseDouble(raw.substring(primera + 1, segunda));
            if (Double.isNaN(precio) || Double.isInfinite(precio)) return null;
            return new CatalogCursor(raw.charAt(0) - '0', precio, raw.substring(segunda + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static CatalogCursor legado(String raw) {
        int barra = raw.indexOf('|');
        if (barra < 1 || barra == raw.length() - 1) throw new IllegalArgumentException("cursor inválido");
        double precio = Double.parseDouble(raw.substring(0, barra));
        if (Double.isNaN(precio) || Double.isInfinite(precio)) throw new IllegalArgumentException("cursor inválido");
        return new CatalogCursor(0, precio, raw.substring(barra + 1));
    }
}

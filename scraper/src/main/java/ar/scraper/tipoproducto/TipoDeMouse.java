package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeMouse extends ResolutorDePeriferico {

    private static final Pattern DPI = Pattern.compile(
            "(?<![a-z0-9.,])(?:(\\d{1,2})[.,]?(\\d{3})\\s?dpi|(\\d{2})k)(?![a-z0-9])");

    private static final Pattern DPI_SUELTO = Pattern.compile("\\d{2}k|\\d{1,2}p\\d{3}");

    public TipoDeMouse() {
        super("Mouse",
                palabras("mouse mice trackball raton sensor g marengo"),
                palabras("teclado skates ptfe"));
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || DPI_SUELTO.matcher(palabra).matches();
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        return super.facetas(p, n).map(f -> List.of(f.get(0), dpi(n)));
    }

    private static String dpi(NombreNormalizado n) {
        Matcher m = DPI.matcher(n.texto());
        if (!m.find()) return "";
        long miles = m.group(3) != null ? Long.parseLong(m.group(3))
                : Math.round(Integer.parseInt(m.group(1) + m.group(2)) / 1000.0);
        return miles + "kdpi";
    }
}

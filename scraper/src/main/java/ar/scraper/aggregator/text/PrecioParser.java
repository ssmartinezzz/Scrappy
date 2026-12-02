package ar.scraper.aggregator.text;

import java.util.OptionalDouble;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public final class PrecioParser {

    private PrecioParser() {}

    private static final Pattern NO_NUMERICO = Pattern.compile("[^0-9.,]");
    private static final Pattern PALABRAS_INVALIDAS =
            Pattern.compile("nan|null|undefined|none", Pattern.CASE_INSENSITIVE);

    public static OptionalDouble parse(String raw) {
        if (StringUtils.isBlank(raw)) return OptionalDouble.empty();
        if (PALABRAS_INVALIDAS.matcher(raw).find()) return OptionalDouble.empty();

        String s = NO_NUMERICO.matcher(raw).replaceAll("");
        if (s.isEmpty()) return OptionalDouble.empty();

        long puntos = s.chars().filter(c -> c == '.').count();
        long comas  = s.chars().filter(c -> c == ',').count();

        if (comas == 1 && puntos >= 1) {
            s = s.replace(".", "").replace(",", ".");
        } else if (comas == 1 && puntos == 0) {
            s = s.replace(",", ".");
        } else if (puntos == 1 && comas == 0) {
            int idx = s.indexOf('.');
            String frac = s.substring(idx + 1);
            if (frac.length() == 3) {
                s = s.replace(".", "");
            } else if (frac.length() <= 2) {
            } else {
                s = s.replace(".", "");
            }
        } else {
            s = s.replace(".", "").replace(",", "");
        }

        double v;
        try {
            v = Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
        return (v > 0 && v < 100_000_000) ? OptionalDouble.of(v) : OptionalDouble.empty();
    }
}

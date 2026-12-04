package ar.scraper.medidas;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Dimensiones {

    public record Dimension(long menorMm, long mayorMm) {
    }

    public record Medida(List<Double> valores, String unidad) {
    }

    private static final Pattern DIMENSION = Pattern.compile(
            "(?<![a-z0-9.])" + Numeros.NUM + "\\s?x\\s?" + Numeros.NUM + "(?:\\s?x\\s?" + Numeros.NUM
                    + ")?\\s?(mm|cm|m)?(?![a-z0-9]|[.,]\\d)");

    private Dimensiones() {
    }

    public static void encontrar(String texto, Consumer<Medida> destino) {
        Matcher m = DIMENSION.matcher(texto);
        while (m.find()) {
            List<Double> valores = new ArrayList<>();
            valores.add(Numeros.parsear(m.group(1)));
            valores.add(Numeros.parsear(m.group(2)));
            if (m.group(3) != null) valores.add(Numeros.parsear(m.group(3)));
            destino.accept(new Medida(List.copyOf(valores), m.group(4)));
        }
    }

    public static String extraer(String texto, Consumer<Dimension> destino) {
        Matcher m = DIMENSION.matcher(texto);
        boolean hubo = false;
        while (m.find()) {
            hubo = true;
            double mm = switch (m.group(4) == null ? "" : m.group(4)) {
                case "mm" -> 1;
                case "cm" -> 10;
                case "m" -> 1000;
                default -> 0;
            };
            if (mm == 0) continue;
            long a = Math.round(Numeros.parsear(m.group(1)) * mm);
            long b = Math.round(Numeros.parsear(m.group(2)) * mm);
            destino.accept(new Dimension(Math.min(a, b), Math.max(a, b)));
        }
        return hubo ? m.reset().replaceAll(" ") : texto;
    }
}

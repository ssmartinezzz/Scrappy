package ar.scraper.catalog;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public final class EscalaDePrecios {

    private static final int FRANJAS = 22;
    private static final long MINIMO = 1_000;
    private static final long MAXIMO = 5_000_000;

    private static final List<Long> BORDES = IntStream.rangeClosed(0, FRANJAS)
            .mapToObj(i -> Math.round(MINIMO * Math.pow((double) MAXIMO / MINIMO, (double) i / FRANJAS)))
            .toList();

    private EscalaDePrecios() {
    }

    public static List<Long> cortes() {
        return BORDES.subList(1, FRANJAS);
    }

    public static List<FranjaDePrecio> armar(Map<Integer, Long> porFranja) {
        if (porFranja.isEmpty()) return List.of();
        return IntStream.range(0, FRANJAS)
                .mapToObj(i -> new FranjaDePrecio(BORDES.get(i), BORDES.get(i + 1), porFranja.getOrDefault(i, 0L)))
                .toList();
    }
}

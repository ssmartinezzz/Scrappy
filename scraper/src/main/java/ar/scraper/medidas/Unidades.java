package ar.scraper.medidas;

import java.util.HashMap;
import java.util.Map;

public final class Unidades {

    private static final Map<String, Unidad> UNIDADES = new HashMap<>();

    static {
        poner("cap", 1024, "tb");
        poner("cap", 1, "gb");
        poner("capmb", 1, "mb");
        poner("peso", 1000, "kg", "kgs", "kilo", "kilos");
        poner("peso", 1, "gr", "grs", "g", "gramos");
        poner("peso", 453.6, "lb", "lbs", "libra", "libras");
        poner("vol", 1, "ml", "cc");
        poner("vol", 1000, "l", "lt", "lts", "litro", "litros");
        poner("vol", 29.57, "oz");
        poner("pot", 1, "w", "watts");
        poner("hz", 1, "hz");
        poner("mhz", 1, "mhz");
        poner("mah", 1, "mah");
        poner("dpi", 1, "dpi");
        poner("pulg", 1, "pulgadas", "\"", "''", "\u201d", "pulg");
        poner("ghz", 1, "ghz");
        poner("uds", 1, "caps", "capsulas", "comprimidos", "tabletas", "softgels");
        poner("serv", 1, "servicios", "servings", "porciones");
    }

    private Unidades() {
    }

    private static void poner(String dimension, double factor, String... nombres) {
        for (String nombre : nombres) UNIDADES.put(nombre, new Unidad(dimension, factor));
    }

    public static Unidad de(String nombre) {
        return UNIDADES.get(nombre);
    }
}

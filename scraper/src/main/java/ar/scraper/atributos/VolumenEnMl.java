package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.medidas.Cantidades;
import org.apache.commons.lang3.StringUtils;

public final class VolumenEnMl {

    static final int MAXIMO_ML = 5000;

    private VolumenEnMl() {
    }

    public static int de(String nombre) {
        if (StringUtils.isBlank(nombre)) return 0;
        double[] primero = {0.0};
        Cantidades.extraer(AccentStripper.strip(nombre.toLowerCase()), (dimension, valor) -> {
            if ("vol".equals(dimension) && primero[0] == 0.0) primero[0] = valor;
        });
        long ml = Math.round(primero[0]);
        return ml > 0 && ml <= MAXIMO_ML ? (int) ml : 0;
    }
}

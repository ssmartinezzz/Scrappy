package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.medidas.Dimensiones;
import ar.scraper.model.atributos.AtributosColchon;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

final class MedidasDeColchon {

    static final double ANCHO_MINIMO_CM = 30;
    static final double ANCHO_MAXIMO_CM = 260;
    static final double LARGO_MINIMO_CM = 60;
    static final double LARGO_MAXIMO_CM = 260;
    static final double ALTO_MINIMO_CM = 3;
    static final double ALTO_MAXIMO_CM = 80;
    private static final double METROS_COMO_MAXIMO_SIN_UNIDAD = 10;

    private MedidasDeColchon() {
    }

    static AtributosColchon de(String nombre) {
        if (StringUtils.isBlank(nombre)) return new AtributosColchon(0, 0, 0);
        List<Dimensiones.Medida> medidas = new ArrayList<>();
        Dimensiones.encontrar(AccentStripper.strip(nombre.toLowerCase()), medidas::add);
        for (Dimensiones.Medida medida : medidas) {
            AtributosColchon colchon = aColchon(enCentimetros(medida));
            if (colchon != null) return colchon;
        }
        return new AtributosColchon(0, 0, 0);
    }

    private static List<Double> enCentimetros(Dimensiones.Medida medida) {
        return medida.valores().stream().map(v -> aCentimetros(v, medida.unidad())).sorted().toList();
    }

    private static double aCentimetros(double valor, String unidad) {
        if (unidad == null) return valor < METROS_COMO_MAXIMO_SIN_UNIDAD ? valor * 100 : valor;
        return switch (unidad) {
            case "m" -> valor * 100;
            case "mm" -> valor / 10;
            default -> valor;
        };
    }

    private static boolean esAltoYAncho(List<Double> ordenadas) {
        return MedidasDeNombre.acotar(ordenadas.get(0), ALTO_MINIMO_CM, ANCHO_MINIMO_CM - 1) > 0
                && MedidasDeNombre.acotar(ordenadas.get(1), ANCHO_MINIMO_CM, ANCHO_MAXIMO_CM) > 0;
    }

    private static AtributosColchon aColchon(List<Double> ordenadas) {
        if (ordenadas.size() == 2 && esAltoYAncho(ordenadas)) {
            return new AtributosColchon((int) Math.round(ordenadas.get(1)), 0, (int) Math.round(ordenadas.get(0)));
        }
        boolean conAlto = ordenadas.size() == 3;
        double alto = conAlto ? ordenadas.get(0) : 0;
        double ancho = ordenadas.get(ordenadas.size() - 2);
        double largo = ordenadas.get(ordenadas.size() - 1);
        if (MedidasDeNombre.acotar(ancho, ANCHO_MINIMO_CM, ANCHO_MAXIMO_CM) == 0
                || MedidasDeNombre.acotar(largo, LARGO_MINIMO_CM, LARGO_MAXIMO_CM) == 0) return null;
        if (conAlto && MedidasDeNombre.acotar(alto, ALTO_MINIMO_CM, ALTO_MAXIMO_CM) == 0) return null;
        return new AtributosColchon((int) Math.round(ancho), (int) Math.round(largo), (int) Math.round(alto));
    }
}

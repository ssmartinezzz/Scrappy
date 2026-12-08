package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.medidas.Cantidades;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class MedidasDeNombre {

    private static final Pattern MILES = Pattern.compile("(\\d)\\.(\\d{3})(?=\\s?(?:w|watts|mah)(?![a-z0-9]))");

    private static final Pattern CENTIMETROS_CUBICOS = Pattern.compile("(?<=\\d)(\\s?)(?:cm3|cm\u00b3)(?![a-z0-9])");

    private final String texto;
    private final Map<String, List<Double>> porDimension;

    private MedidasDeNombre(String texto, Map<String, List<Double>> porDimension) {
        this.texto = texto;
        this.porDimension = porDimension;
    }

    static MedidasDeNombre de(String nombre) {
        if (StringUtils.isBlank(nombre)) return new MedidasDeNombre("", Map.of());
        String sinMiles = MILES.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll("$1$2");
        String texto = CENTIMETROS_CUBICOS.matcher(sinMiles).replaceAll("$1cc");
        Map<String, List<Double>> medidas = new HashMap<>();
        Cantidades.extraer(texto, (dimension, valor) ->
                medidas.computeIfAbsent(dimension, k -> new ArrayList<>()).add(valor));
        return new MedidasDeNombre(texto, medidas);
    }

    String texto() {
        return texto;
    }

    List<Double> valores(String dimension) {
        return porDimension.getOrDefault(dimension, List.of());
    }

    double primero(String dimension, double minimo, double maximo) {
        List<Double> valores = valores(dimension);
        return valores.isEmpty() ? 0.0 : acotar(valores.get(0), minimo, maximo);
    }

    static double acotar(double valor, double minimo, double maximo) {
        return valor >= minimo && valor <= maximo ? valor : 0.0;
    }

    static double redondear(double valor, int decimales) {
        double escala = Math.pow(10, decimales);
        return Math.round(valor * escala) / escala;
    }
}

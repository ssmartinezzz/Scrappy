package ar.scraper.medidas;

public final class Numeros {

    public static final String NUM = "(\\d+(?:[.,]\\d+)?)";

    private Numeros() {
    }

    public static double parsear(String s) {
        return Double.parseDouble(s.replace(',', '.'));
    }
}

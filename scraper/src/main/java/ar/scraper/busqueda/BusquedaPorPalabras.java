package ar.scraper.busqueda;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.medidas.Unidades;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class BusquedaPorPalabras implements Predicate<Product> {

    private static final int MAX_PALABRAS = 20;
    private static final Pattern NUMERO = Pattern.compile("\\d+(?:[.,]\\d+)?");
    private static final Pattern CANTIDAD = Pattern.compile("(" + NUMERO + ")(\\D+)");

    private final List<Termino> terminos;

    private BusquedaPorPalabras(List<Termino> terminos) {
        this.terminos = terminos;
    }

    public static BusquedaPorPalabras de(String q) {
        String[] palabras = StringUtils.split(normalizar(StringUtils.normalizeSpace(StringUtils.defaultString(q))));
        List<Termino> terminos = new ArrayList<>();
        for (int i = 0; i < palabras.length; i++) {
            boolean unidadSuelta = i + 1 < palabras.length && NUMERO.matcher(palabras[i]).matches()
                    && Unidades.de(palabras[i + 1]) != null;
            terminos.add(unidadSuelta ? new Termino(palabras[i], palabras[++i]) : Termino.de(palabras[i]));
        }
        return new BusquedaPorPalabras(terminos.stream().distinct().limit(MAX_PALABRAS).toList());
    }

    public boolean estaVacia() {
        return terminos.isEmpty();
    }

    public List<Termino> terminos() {
        return terminos;
    }

    @Override
    public boolean test(Product p) {
        String texto = normalizar(p.nombre() + '\n' + StringUtils.defaultString(p.marca()));
        for (Termino termino : terminos) {
            if (!termino.estaEn(texto)) return false;
        }
        return true;
    }

    private static String normalizar(String s) {
        return AccentStripper.strip(s.toLowerCase(Locale.ROOT));
    }

    public record Termino(String palabra, String unidad) {

        private static Termino de(String palabra) {
            var cantidad = CANTIDAD.matcher(palabra);
            return cantidad.matches() && Unidades.de(cantidad.group(2)) != null
                    ? new Termino(cantidad.group(1), cantidad.group(2))
                    : new Termino(palabra, "");
        }

        public boolean empiezaConNumero() {
            return esDigito(palabra, 0);
        }

        private boolean estaEn(String texto) {
            if (!empiezaConNumero()) return texto.contains(palabra);
            for (int i = texto.indexOf(palabra); i >= 0; i = texto.indexOf(palabra, i + 1)) {
                if (!sigueAOtroNumero(texto, i) && tieneLaUnidad(texto, i + palabra.length())) return true;
            }
            return false;
        }

        private static boolean sigueAOtroNumero(String texto, int inicio) {
            boolean decimal = inicio > 0 && (texto.charAt(inicio - 1) == '.' || texto.charAt(inicio - 1) == ',');
            return esDigito(texto, decimal ? inicio - 2 : inicio - 1);
        }

        private boolean tieneLaUnidad(String texto, int desde) {
            if (texto.startsWith(unidad, desde)) return true;
            int i = desde;
            while (i < texto.length() && Character.isSpaceChar(texto.charAt(i))) i++;
            int fin = i + unidad.length();
            return i > desde && texto.startsWith(unidad, i)
                    && (fin == texto.length() || !Character.isLetterOrDigit(texto.charAt(fin)));
        }

        private static boolean esDigito(String texto, int i) {
            return i >= 0 && i < texto.length() && texto.charAt(i) >= '0' && texto.charAt(i) <= '9';
        }
    }
}

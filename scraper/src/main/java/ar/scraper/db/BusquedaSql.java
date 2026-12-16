package ar.scraper.db;

import ar.scraper.busqueda.BusquedaPorPalabras;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

record BusquedaSql(String condicion, List<Object> params, boolean usaTrigrama) {

    private static final int LARGO_TRIGRAMA = 3;
    private static final char ESPACIO_DURO = ' ';
    private static final String SIN_NUMERO_ANTES = "(?<![0-9])(?<![0-9][.,])";
    private static final String FIN_DE_PALABRA = "(?![[:alnum:]])";
    private static final Map<Character, String> CON_ACENTOS = Map.of(
            'a', "[aáàä]", 'e', "[eéèë]", 'i', "[iíìï]", 'o', "[oóòö]", 'u', "[uúùü]", 'n', "[nñ]");

    static BusquedaSql de(String q) {
        List<String> condiciones = new ArrayList<>();
        List<Object> params = new ArrayList<>();
        boolean usaTrigrama = false;
        for (var termino : BusquedaPorPalabras.de(q).terminos()) {
            boolean indexable = termino.empiezaConNumero()
                    ? tieneTrigrama(like(termino.palabra() + termino.unidad()))
                    : tieneTrigrama(termino.palabra());
            List<Object> propios = termino.empiezaConNumero()
                    ? List.of(new TextArray(candidatos(termino)), regexDeNumero(termino))
                    : List.of(regex(termino.palabra()));
            condiciones.add("(" + enColumna("p.nombre", termino, indexable) + " OR "
                    + enColumna("p.marca", termino, indexable) + ")");
            params.addAll(propios);
            params.addAll(propios);
            usaTrigrama |= indexable;
        }
        return new BusquedaSql(String.join(" AND ", condiciones), List.copyOf(params), usaTrigrama);
    }

    private static String enColumna(String columna, BusquedaPorPalabras.Termino termino, boolean indexable) {
        String sinIndice = "(" + columna + " || '')";
        String buscada = indexable ? columna : sinIndice;
        return termino.empiezaConNumero()
                ? "(" + buscada + " ILIKE ANY(?) AND " + sinIndice + " ~* ?)"
                : buscada + " ~* ?";
    }

    private static List<String> candidatos(BusquedaPorPalabras.Termino termino) {
        String numero = "%" + like(termino.palabra());
        String unidad = like(termino.unidad()) + "%";
        return termino.unidad().isEmpty()
                ? List.of(numero + unidad)
                : List.of(numero + unidad, numero + "% " + unidad, numero + "%" + ESPACIO_DURO + unidad);
    }

    private static String regexDeNumero(BusquedaPorPalabras.Termino termino) {
        String numero = SIN_NUMERO_ANTES + regex(termino.palabra());
        if (termino.unidad().isEmpty()) return numero;
        String unidad = regex(termino.unidad());
        return numero + "(" + unidad + "|[ " + ESPACIO_DURO + "]+" + unidad + FIN_DE_PALABRA + ")";
    }

    private static String regex(String palabra) {
        StringBuilder sb = new StringBuilder();
        for (char c : palabra.toCharArray()) {
            if (esSimboloAscii(c)) sb.append('\\');
            sb.append(CON_ACENTOS.getOrDefault(c, String.valueOf(c)));
        }
        return sb.toString();
    }

    private static String like(String palabra) {
        StringBuilder sb = new StringBuilder();
        for (char c : palabra.toCharArray()) {
            if (esSimboloAscii(c)) sb.append('\\');
            sb.append(CON_ACENTOS.containsKey(c) ? '_' : c);
        }
        return sb.toString();
    }

    private static boolean esSimboloAscii(char c) {
        return c < 128 && !Character.isLetterOrDigit(c);
    }

    private static boolean tieneTrigrama(String texto) {
        int seguidos = 0;
        for (char c : texto.toCharArray()) {
            seguidos = Character.isLetterOrDigit(c) ? seguidos + 1 : 0;
            if (seguidos == LARGO_TRIGRAMA) return true;
        }
        return false;
    }
}

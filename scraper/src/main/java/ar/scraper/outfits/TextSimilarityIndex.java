package ar.scraper.outfits;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class TextSimilarityIndex {

    private static final int LARGO_MINIMO_TOKEN = 2;

    private static final List<ExtractorDeRasgos> EXTRACTORES_POR_DEFECTO =
            List.of(new RasgosBase(), new RasgosCapacidad(), new RasgosDeAtributos());

    private static final TextSimilarityIndex SIN_DATOS = new TextSimilarityIndex(List.of());

    private final String[] urls;
    private final Map<String, Integer> ordinalPorUrl;
    private final String[] terminos;
    private final int[] docInicio;
    private final int[] docTerminos;
    private final float[] docPesos;
    private final int[] postingInicio;
    private final int[] postingDocs;
    private final float[] postingPesos;

    public TextSimilarityIndex(List<Product> productos) {
        this(productos, EXTRACTORES_POR_DEFECTO);
    }

    public TextSimilarityIndex(List<Product> productos, List<ExtractorDeRasgos> extractores) {
        int n = productos.size();
        urls = new String[n];
        ordinalPorUrl = new HashMap<>(Math.max(16, n * 2));
        Map<String, Integer> vocabulario = new HashMap<>();
        docInicio = new int[n + 1];
        IntLista ids = new IntLista();
        IntLista frecuencias = new IntLista();
        for (int i = 0; i < n; i++) {
            Product p = productos.get(i);
            urls[i] = StringUtils.defaultString(p.url());
            ordinalPorUrl.putIfAbsent(urls[i], i);
            int[] doc = idsOrdenados(tokens(p, extractores), vocabulario);
            int j = 0;
            while (j < doc.length) {
                int k = j;
                while (k < doc.length && doc[k] == doc[j]) k++;
                ids.agregar(doc[j]);
                frecuencias.agregar(k - j);
                j = k;
            }
            docInicio[i + 1] = ids.tamanio();
        }
        docTerminos = ids.aArray();
        int[] tf = frecuencias.aArray();

        terminos = new String[vocabulario.size()];
        vocabulario.forEach((t, id) -> terminos[id] = t);
        int[] df = new int[terminos.length];
        for (int t : docTerminos) df[t]++;
        double[] idf = new double[terminos.length];
        for (int t = 0; t < idf.length; t++) idf[t] = Math.log((1.0 + n) / (1.0 + df[t])) + 1.0;

        docPesos = new float[docTerminos.length];
        for (int i = 0; i < n; i++) {
            double norma = 0;
            for (int e = docInicio[i]; e < docInicio[i + 1]; e++) {
                double w = (1.0 + Math.log(tf[e])) * idf[docTerminos[e]];
                docPesos[e] = (float) w;
                norma += w * w;
            }
            norma = Math.sqrt(norma);
            if (norma == 0) continue;
            for (int e = docInicio[i]; e < docInicio[i + 1]; e++) docPesos[e] = (float) (docPesos[e] / norma);
        }

        postingInicio = new int[terminos.length + 1];
        for (int t = 0; t < df.length; t++) postingInicio[t + 1] = postingInicio[t] + df[t];
        postingDocs = new int[docTerminos.length];
        postingPesos = new float[docTerminos.length];
        int[] cursor = Arrays.copyOf(postingInicio, terminos.length);
        for (int i = 0; i < n; i++) {
            for (int e = docInicio[i]; e < docInicio[i + 1]; e++) {
                int pos = cursor[docTerminos[e]]++;
                postingDocs[pos] = i;
                postingPesos[pos] = docPesos[e];
            }
        }
    }

    public static TextSimilarityIndex sinDatos() {
        return SIN_DATOS;
    }

    public double puntaje(double[] puntajes, String url) {
        Integer ordinal = url == null ? null : ordinalPorUrl.get(url);
        return ordinal == null ? 0.0 : puntajes[ordinal];
    }

    public int ordinal(String url) {
        Integer ordinal = url == null ? null : ordinalPorUrl.get(url);
        return ordinal == null ? -1 : ordinal;
    }

    public int tamanio() {
        return urls.length;
    }

    public boolean contiene(String url) {
        return url != null && ordinalPorUrl.containsKey(url);
    }

    public Map<String, Double> vectorDe(String url) {
        Integer ordinal = url == null ? null : ordinalPorUrl.get(url);
        if (ordinal == null) return Map.of();
        Map<String, Double> vector = new HashMap<>();
        for (int e = docInicio[ordinal]; e < docInicio[ordinal + 1]; e++) {
            vector.put(terminos[docTerminos[e]], (double) docPesos[e]);
        }
        return vector;
    }

    public Perfil perfil(Map<String, Double> pesosPorUrl) {
        Map<Integer, Double> acumulado = new HashMap<>();
        for (Map.Entry<String, Double> entrada : pesosPorUrl.entrySet()) {
            Integer ordinal = ordinalPorUrl.get(entrada.getKey());
            if (ordinal == null) continue;
            for (int e = docInicio[ordinal]; e < docInicio[ordinal + 1]; e++) {
                acumulado.merge(docTerminos[e], entrada.getValue() * docPesos[e], Double::sum);
            }
        }
        int[] ids = new int[acumulado.size()];
        double[] pesos = new double[ids.length];
        int i = 0;
        for (Map.Entry<Integer, Double> entrada : acumulado.entrySet()) {
            ids[i] = entrada.getKey();
            pesos[i++] = entrada.getValue();
        }
        return new Perfil(ids, pesos);
    }

    public double[] puntuar(Perfil perfil) {
        double[] puntajes = new double[urls.length];
        for (int i = 0; i < perfil.terminos.length; i++) {
            int t = perfil.terminos[i];
            double w = perfil.pesos[i];
            for (int e = postingInicio[t]; e < postingInicio[t + 1]; e++) {
                puntajes[postingDocs[e]] += w * postingPesos[e];
            }
        }
        return puntajes;
    }

    public List<String> topK(Perfil perfil, int k, Set<String> excluir) {
        if (k <= 0 || perfil.estaVacio()) return List.of();
        double[] puntajes = puntuar(perfil);
        PriorityQueue<int[]> mejores = new PriorityQueue<>(k + 1, (a, b) -> peorPrimero(puntajes, a[0], b[0]));
        for (int i = 0; i < puntajes.length; i++) {
            if (puntajes[i] <= 0 || ordinalPorUrl.get(urls[i]) != i || excluir.contains(urls[i])) continue;
            mejores.add(new int[]{i});
            if (mejores.size() > k) mejores.poll();
        }
        List<String> resultado = new ArrayList<>(mejores.size());
        while (!mejores.isEmpty()) resultado.add(urls[mejores.poll()[0]]);
        Collections.reverse(resultado);
        return resultado;
    }

    private static int peorPrimero(double[] puntajes, int a, int b) {
        int c = Double.compare(puntajes[a], puntajes[b]);
        return c != 0 ? c : Integer.compare(b, a);
    }

    private static List<String> tokens(Product p, List<ExtractorDeRasgos> extractores) {
        List<String> tokens = new ArrayList<>();
        String nombre = normalizar(p.nombre());
        int inicio = -1;
        for (int i = 0; i <= nombre.length(); i++) {
            boolean alfanumerico = i < nombre.length() && Character.isLetterOrDigit(nombre.charAt(i));
            if (alfanumerico && inicio < 0) inicio = i;
            if (!alfanumerico && inicio >= 0) {
                if (i - inicio >= LARGO_MINIMO_TOKEN) tokens.add(nombre.substring(inicio, i));
                inicio = -1;
            }
        }
        for (ExtractorDeRasgos extractor : extractores) extractor.agregar(p, tokens::add);
        return tokens;
    }

    public static String normalizar(String s) {
        return StringUtils.isBlank(s) ? "" : AccentStripper.strip(s.toLowerCase(Locale.ROOT));
    }

    private static int[] idsOrdenados(List<String> tokens, Map<String, Integer> vocabulario) {
        int[] ids = new int[tokens.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = vocabulario.computeIfAbsent(tokens.get(i), t -> vocabulario.size());
        }
        Arrays.sort(ids);
        return ids;
    }

    public static final class Perfil {
        private final int[] terminos;
        private final double[] pesos;

        private Perfil(int[] terminos, double[] pesos) {
            this.terminos = terminos;
            this.pesos = pesos;
        }

        public boolean estaVacio() {
            return terminos.length == 0;
        }

        public double norma() {
            double suma = 0.0;
            for (double w : pesos) suma += w * w;
            return Math.sqrt(suma);
        }
    }

    private static final class IntLista {
        private int[] datos = new int[1024];
        private int tamanio;

        void agregar(int v) {
            if (tamanio == datos.length) datos = Arrays.copyOf(datos, datos.length * 2);
            datos[tamanio++] = v;
        }

        int tamanio() {
            return tamanio;
        }

        int[] aArray() {
            return Arrays.copyOf(datos, tamanio);
        }
    }
}

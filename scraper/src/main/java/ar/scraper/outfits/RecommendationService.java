package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;

public class RecommendationService {

    private static final int    BONUS_OFERTA_REAL_FLAG      = 25;
    private static final int    BONUS_BADGE_OFERTA_REAL      = 15;
    private static final int    BONUS_BADGE_PRECIO_HIST_BAJO = 15;
    private static final int    BONUS_BADGE_PRECIO_BAJO      = 10;
    private static final int    BONUS_TENDENCIA_ACTIVA       = 8;

    private static final double BOOST_STEP_PER_LIKE = 0.15;
    private static final int    BOOST_LIKES_CAP      = 5;
    private static final double BOOST_MULTIPLIER_CAP = 1.75;
    private static final double PERFIL_AMPLITUD     = 0.75;

    private static final Comparator<Puntuado> ORDEN_BASE = Comparator
            .comparingDouble(Puntuado::scoreNegado)
            .thenComparingInt(Puntuado::scoreP)
            .thenComparing(Puntuado::url);

    public List<Product> rank(List<Product> productos, OutfitService.FeedbackModel feedback) {
        return rankPagina(productos, feedback, 0, Integer.MAX_VALUE).productos();
    }

    public PaginaRankeada rankPagina(List<Product> productos, OutfitService.FeedbackModel feedback,
            int desde, int tamanio) {
        return rankPagina(productos, feedback, desde, tamanio, false);
    }

    public PaginaRankeada rankPagina(List<Product> productos, OutfitService.FeedbackModel feedback,
            int desde, int tamanio, boolean empateComoAgrupado) {
        return rankear(productos, feedback, null, desde, tamanio, empateComoAgrupado);
    }

    public PaginaRankeada rankPagina(List<Product> productos, OutfitService.FeedbackModel feedback,
            TasteProfile perfil, int desde, int tamanio, boolean empateComoAgrupado) {
        return rankear(productos, feedback, perfil == null ? TasteProfile.sinDatos() : perfil,
                desde, tamanio, empateComoAgrupado);
    }

    private PaginaRankeada rankear(List<Product> productos, OutfitService.FeedbackModel feedback,
            TasteProfile perfil, int desde, int tamanio, boolean empateComoAgrupado) {
        if (productos == null) return new PaginaRankeada(List.of(), 0);
        OutfitService.FeedbackModel modelo = feedback != null ? feedback : OutfitService.FeedbackModel.empty();

        Map<String, Integer> boostLikeCount = modelo.boostLikeCount();
        boolean porPerfil = perfil != null;
        boolean usaClave = !porPerfil && (!modelo.exclude().isEmpty() || !boostLikeCount.isEmpty());

        Desempate desempate = new Desempate(productos, empateComoAgrupado);
        Comparator<Puntuado> orden = ORDEN_BASE.thenComparing(desempate::comparar);

        long necesarios = Math.max(1L, (long) desde + tamanio);
        PriorityQueue<Puntuado> mejores = new PriorityQueue<>(
                (int) Math.min(necesarios, productos.size() + 1L), orden.reversed());
        int total;
        if (porPerfil && perfil.usaEmbeddings()) {
            total = rankearPodado(productos, modelo, perfil, necesarios, mejores, desempate);
        } else {
            total = 0;
            for (Product p : productos) {
                String clave = usaClave ? OutfitService.FeedbackModel.keyOf(p) : null;
                if (descartado(p, porPerfil, modelo, clave)) continue;
                insertar(mejores, necesarios, p, -puntaje(p, perfil, boostLikeCount, clave), total++, desempate);
            }
        }

        Puntuado[] ordenados = mejores.toArray(new Puntuado[0]);
        Arrays.sort(ordenados, orden);
        List<Product> pagina = new ArrayList<>();
        for (int i = desde; i < ordenados.length; i++) {
            pagina.add(ordenados[i].producto());
        }
        return new PaginaRankeada(pagina, total);
    }

    Desempate desempate(List<Product> productos, boolean agrupado) {
        return new Desempate(productos, agrupado);
    }

    Seleccion seleccion(Desempate desempate, int capacidad) {
        return new Seleccion(desempate, capacidad);
    }

    double puntajePerfil(Product p, TasteProfile perfil, double coseno) {
        return puntajePerfil(baseMlScore(p), perfil.afinidad(p, coseno));
    }

    double puntajePerfil(double base, double afinidad) {
        return base * (1.0 + PERFIL_AMPLITUD * afinidad);
    }

    final class Seleccion {
        private final Desempate desempate;
        private final int capacidad;
        private final Comparator<Puntuado> orden;
        private final PriorityQueue<Puntuado> mejores;

        private Seleccion(Desempate desempate, int capacidad) {
            this.desempate = desempate;
            this.capacidad = capacidad;
            this.orden = ORDEN_BASE.thenComparing(desempate::comparar);
            this.mejores = new PriorityQueue<>(capacidad + 1, orden.reversed());
        }

        void ofrecer(Product p, double puntaje, int posicion) {
            insertar(mejores, capacidad, p, -puntaje, posicion, desempate);
        }

        List<Product> ordenados() {
            Puntuado[] arreglo = mejores.toArray(new Puntuado[0]);
            Arrays.sort(arreglo, orden);
            List<Product> lista = new ArrayList<>(arreglo.length);
            for (Puntuado x : arreglo) lista.add(x.producto());
            return lista;
        }
    }

    static boolean admitido(Product p, OutfitService.FeedbackModel modelo) {
        return !descartado(p, true, modelo, null);
    }

    private static boolean descartado(Product p, boolean porPerfil, OutfitService.FeedbackModel modelo,
            String clave) {
        if (!EligibilityPolicy.elegibleEnFeed(p)) return true;
        String url = StringUtils.defaultString(p.url());
        if (excluido(porPerfil, modelo.exclude(), url, clave)) return true;
        return p.categoria() != null && modelo.excludeCategoria().contains(p.categoria());
    }

    private void insertar(PriorityQueue<Puntuado> mejores, long necesarios, Product p, double scoreNegado,
            int posicion, Desempate desempate) {
        int scoreP = p.ml() != null ? p.ml().scoreP() : 50;
        String url = StringUtils.defaultString(p.url());
        if (mejores.size() < necesarios) {
            mejores.add(new Puntuado(p, scoreNegado, scoreP, url, posicion));
        } else if (entraAntesQue(scoreNegado, scoreP, url, p, posicion, mejores.peek(), desempate)) {
            mejores.poll();
            mejores.add(new Puntuado(p, scoreNegado, scoreP, url, posicion));
        }
    }

    private int rankearPodado(List<Product> productos, OutfitService.FeedbackModel modelo, TasteProfile perfil,
            long necesarios, PriorityQueue<Puntuado> mejores, Desempate desempate) {
        Product[] candidatos = new Product[productos.size()];
        double[] cotaSuperior = new double[candidatos.length];
        UmbralTopN umbral = new UmbralTopN((int) Math.min(necesarios, candidatos.length));
        int total = 0;
        for (Product p : productos) {
            if (descartado(p, true, modelo, null)) continue;
            double base = baseMlScore(p);
            double parte = perfil.cotaBarata(p);
            double inferior;
            double superior;
            if (Double.isNaN(parte)) {
                inferior = superior = base * (1.0 + PERFIL_AMPLITUD * perfil.afinidad(p));
            } else {
                double a = base * (1.0 + PERFIL_AMPLITUD * TasteProfile.afinidadMinima(parte));
                double b = base * (1.0 + PERFIL_AMPLITUD * TasteProfile.afinidadMaxima(parte));
                inferior = Math.min(a, b);
                superior = Math.max(a, b);
            }
            umbral.ofrecer(inferior);
            candidatos[total] = p;
            cotaSuperior[total] = superior;
            total++;
        }
        double minimo = umbral.valor();
        for (int i = 0; i < total; i++) {
            if (cotaSuperior[i] < minimo) continue;
            Product p = candidatos[i];
            insertar(mejores, necesarios, p, -puntaje(p, perfil, null, null), i, desempate);
        }
        return total;
    }

    private static final class UmbralTopN {
        private final double[] heap;
        private int tamanio;

        UmbralTopN(int capacidad) {
            this.heap = new double[capacidad];
        }

        void ofrecer(double valor) {
            if (heap.length == 0) return;
            if (tamanio < heap.length) {
                heap[tamanio] = valor;
                subir(tamanio++);
            } else if (valor > heap[0]) {
                heap[0] = valor;
                bajar();
            }
        }

        double valor() {
            return tamanio < heap.length || heap.length == 0 ? Double.NEGATIVE_INFINITY : heap[0];
        }

        private void subir(int desde) {
            int i = desde;
            while (i > 0) {
                int padre = (i - 1) / 2;
                if (heap[padre] <= heap[i]) return;
                intercambiar(padre, i);
                i = padre;
            }
        }

        private void bajar() {
            int i = 0;
            while (true) {
                int menor = i;
                int izquierdo = 2 * i + 1;
                int derecho = izquierdo + 1;
                if (izquierdo < tamanio && heap[izquierdo] < heap[menor]) menor = izquierdo;
                if (derecho < tamanio && heap[derecho] < heap[menor]) menor = derecho;
                if (menor == i) return;
                intercambiar(menor, i);
                i = menor;
            }
        }

        private void intercambiar(int a, int b) {
            double t = heap[a];
            heap[a] = heap[b];
            heap[b] = t;
        }
    }

    private static boolean excluido(boolean porPerfil, Set<String> exclude, String url, String clave) {
        return porPerfil ? exclude.contains(url) : clave != null && exclude.contains(clave);
    }

    private double puntaje(Product p, TasteProfile perfil, Map<String, Integer> boostLikeCount, String clave) {
        if (perfil == null) return finalScore(p, boostLikeCount, clave);
        return baseMlScore(p) * (1.0 + PERFIL_AMPLITUD * perfil.afinidad(p));
    }

    private static boolean entraAntesQue(double scoreNegado, int scoreP, String url, Product p, int posicion,
            Puntuado peor, Desempate desempate) {
        int c = Double.compare(scoreNegado, peor.scoreNegado());
        if (c == 0) c = Integer.compare(scoreP, peor.scoreP());
        if (c == 0) c = url.compareTo(peor.url());
        if (c == 0) c = desempate.comparar(p, posicion, peor.producto(), peor.posicion());
        return c < 0;
    }

    public record PaginaRankeada(List<Product> productos, int total) {}

    private record Puntuado(Product producto, double scoreNegado, int scoreP, String url, int posicion) {}

    static final class Desempate {
        private final List<Product> productos;
        private final boolean agrupado;
        private Map<String, Integer> ordenDeCategoria;

        private Desempate(List<Product> productos, boolean agrupado) {
            this.productos = productos;
            this.agrupado = agrupado;
        }

        int comparar(Puntuado a, Puntuado b) {
            return comparar(a.producto(), a.posicion(), b.producto(), b.posicion());
        }

        int comparar(Product a, int posicionA, Product b, int posicionB) {
            if (agrupado) {
                String categoriaA = StringUtils.defaultString(a.categoria());
                String categoriaB = StringUtils.defaultString(b.categoria());
                if (!categoriaA.equals(categoriaB)) {
                    Map<String, Integer> orden = ordenDeCategoria();
                    return Integer.compare(orden.get(categoriaA), orden.get(categoriaB));
                }
            }
            return Integer.compare(posicionA, posicionB);
        }

        private Map<String, Integer> ordenDeCategoria() {
            if (ordenDeCategoria == null) {
                Map<String, Integer> orden = new HashMap<>();
                for (Product p : productos) orden.putIfAbsent(StringUtils.defaultString(p.categoria()), orden.size());
                ordenDeCategoria = orden;
            }
            return ordenDeCategoria;
        }
    }

    private double finalScore(Product p, Map<String, Integer> boostLikeCount, String clave) {
        double base = baseMlScore(p);
        double multiplier = boostMultiplier(boostLikeCount, clave);
        return base * multiplier;
    }

    public double baseMlScore(Product p) {
        Product.MlScore ml = p.ml() != null ? p.ml() : Product.MlScore.EMPTY;
        double base = 100 - ml.scoreP();

        if (ml.ofertaReal()) base += BONUS_OFERTA_REAL_FLAG;
        List<String> badges = ml.badges() != null ? ml.badges() : List.of();
        if (badges.contains("verified_deal")) base += BONUS_BADGE_OFERTA_REAL;
        if (badges.contains("all_time_low"))  base += BONUS_BADGE_PRECIO_HIST_BAJO;
        if (badges.contains("below_market"))  base += BONUS_BADGE_PRECIO_BAJO;

        String tendencia = ml.tendencia() != null ? ml.tendencia() : "estable";
        if (!tendencia.isBlank() && !"estable".equals(tendencia)) base += BONUS_TENDENCIA_ACTIVA;

        return base;
    }

    private double boostMultiplier(Map<String, Integer> boostLikeCount, String clave) {
        int likes = clave == null ? 0 : boostLikeCount.getOrDefault(clave, 0);
        double multiplier = 1.0 + Math.min(likes, BOOST_LIKES_CAP) * BOOST_STEP_PER_LIKE;
        return Math.min(multiplier, BOOST_MULTIPLIER_CAP);
    }
}

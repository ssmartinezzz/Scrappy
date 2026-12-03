package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class CandidateSources {

    static final int K_PERFIL = 400;
    static final int K_VISUAL = 200;
    static final int K_TENDENCIA = 200;
    static final double PESO_PERFIL = 0.6;
    static final double PESO_VISUAL = 0.25;
    static final double PESO_TENDENCIA = 0.15;

    private static final Comparator<Vecino> MEJOR_VECINO = Comparator
            .comparingDouble(Vecino::coseno).reversed()
            .thenComparing(Vecino::clave);

    private final RecommendationService servicio;

    public CandidateSources(RecommendationService servicio) {
        this.servicio = servicio;
    }

    public record Candidato(Product producto, double puntaje) {}

    public record Pool(List<Candidato> candidatos, int total, List<Product> exploracion) {
        public List<Product> productos() {
            List<Product> lista = new ArrayList<>(candidatos.size());
            for (Candidato c : candidatos) lista.add(c.producto());
            return lista;
        }
    }

    private record Vecino(Product producto, double coseno, String clave) {}

    private static final class Entrada {
        private final Product producto;
        private double puntaje;

        Entrada(Product producto) {
            this.producto = producto;
        }
    }

    static String clave(Product p) {
        return StringUtils.isNotBlank(p.url()) ? p.url() : "\0" + System.identityHashCode(p);
    }

    static double[] pesos(boolean hayPerfil, boolean hayVisual) {
        double perfil = hayPerfil ? PESO_PERFIL : 0.0;
        double visual = hayVisual ? PESO_VISUAL : 0.0;
        double suma = perfil + visual + PESO_TENDENCIA;
        return new double[]{perfil / suma, visual / suma, PESO_TENDENCIA / suma};
    }

    static final int MAX_POOL = K_PERFIL + K_VISUAL + K_TENDENCIA;

    public Pool generar(List<Product> productos, OutfitService.FeedbackModel modelo, TasteProfile perfil,
                        boolean empateAgrupado) {
        return generar(productos, modelo, perfil, empateAgrupado, null);
    }

    public Pool generar(List<Product> productos, OutfitService.FeedbackModel feedback, TasteProfile perfil,
                        boolean empateAgrupado, ExplorationSample muestra) {
        OutfitService.FeedbackModel modelo = feedback != null ? feedback : OutfitService.FeedbackModel.empty();
        TasteProfile gusto = perfil == null ? TasteProfile.sinDatos() : perfil;
        boolean hayPerfil = !gusto.vacio();
        boolean hayVisual = gusto.usaEmbeddings();
        double[] pesos = pesos(hayPerfil, hayVisual);

        RecommendationService.Desempate desempate = servicio.desempate(productos, empateAgrupado);
        RecommendationService.Seleccion tendencia = servicio.seleccion(desempate, K_TENDENCIA);
        RecommendationService.Seleccion delPerfil = servicio.seleccion(desempate, hayPerfil ? K_PERFIL : 0);
        PriorityQueue<Vecino> vecinos = new PriorityQueue<>(K_VISUAL + 1, MEJOR_VECINO.reversed());
        int total = 0;
        for (Product p : productos) {
            if (!RecommendationService.admitido(p, modelo)) continue;
            double coseno = hayVisual ? gusto.similitudVisual(p) : Double.NaN;
            tendencia.ofrecer(p, servicio.baseMlScore(p), total);
            if (hayPerfil) delPerfil.ofrecer(p, servicio.puntajePerfil(p, gusto, coseno), total);
            if (!Double.isNaN(coseno)) ofrecerVecino(vecinos, p, coseno);
            if (muestra != null && !gusto.tocado(p)) muestra.ofrecer(p);
            total++;
        }

        Map<String, Entrada> entradas = new LinkedHashMap<>();
        sumar(entradas, tendencia.ordenados(), K_TENDENCIA, pesos[2]);
        if (hayPerfil) sumar(entradas, delPerfil.ordenados(), K_PERFIL, pesos[0]);
        if (hayVisual) sumar(entradas, ordenarVecinos(vecinos), K_VISUAL, pesos[1]);

        List<Candidato> ordenados = new ArrayList<>(entradas.size());
        for (Map.Entry<String, Entrada> e : entradas.entrySet()) {
            ordenados.add(new Candidato(e.getValue().producto, e.getValue().puntaje));
        }
        ordenados.sort(Comparator.comparingDouble(Candidato::puntaje).reversed()
                .thenComparing(c -> clave(c.producto())));
        List<Product> exploracion = List.of();
        if (muestra != null) {
            Set<String> clavesPool = new HashSet<>();
            for (Candidato c : ordenados) clavesPool.add(clave(c.producto()));
            exploracion = muestra.sin(clavesPool, muestra.capacidad() - MAX_POOL);
        }
        return new Pool(ordenados, total, exploracion);
    }

    private static void sumar(Map<String, Entrada> entradas, List<Product> ranking, int k, double peso) {
        for (int i = 0; i < ranking.size(); i++) {
            Product p = ranking.get(i);
            Entrada e = entradas.computeIfAbsent(clave(p), c -> new Entrada(p));
            e.puntaje += peso * (1.0 - (double) i / k);
        }
    }

    private static void ofrecerVecino(PriorityQueue<Vecino> mejores, Product p, double coseno) {
        if (mejores.size() >= K_VISUAL && coseno < mejores.peek().coseno()) return;
        Vecino candidato = new Vecino(p, coseno, clave(p));
        if (mejores.size() < K_VISUAL) {
            mejores.add(candidato);
        } else if (MEJOR_VECINO.compare(candidato, mejores.peek()) < 0) {
            mejores.poll();
            mejores.add(candidato);
        }
    }

    private static List<Product> ordenarVecinos(PriorityQueue<Vecino> mejores) {
        Vecino[] ordenados = mejores.toArray(new Vecino[0]);
        Arrays.sort(ordenados, MEJOR_VECINO);
        List<Product> lista = new ArrayList<>(ordenados.length);
        for (Vecino v : ordenados) lista.add(v.producto());
        return lista;
    }
}

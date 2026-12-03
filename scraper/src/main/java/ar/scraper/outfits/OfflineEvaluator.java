package ar.scraper.outfits;

import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OfflineEvaluator {

    public static final int DWELL_POSITIVO_MS = 2000;
    public static final int DIVISOR_HOLDOUT = 5;
    public static final double PESO_POSITIVO = 1.0;
    public static final double PESO_NEGATIVO = -0.5;

    private static final String TIPO_LIKE = "like";
    private static final String TIPO_DISLIKE = "dislike";
    private static final String TIPO_IMPRESION = "impresion";
    private static final Set<String> TIPOS_POSITIVOS = Set.of(TIPO_LIKE, "ver", "favorito", "detalle");
    private static final String ESTILO_CATALOGO = "catalog";

    private OfflineEvaluator() {}

    public record Historial(UUID usuarioId, List<RecomendacionEventoRegistrado> eventos,
                            Set<String> positivos, Set<String> negativos, Instant corte) {
        public Historial(UUID usuarioId, List<RecomendacionEventoRegistrado> eventos,
                         Set<String> positivos, Set<String> negativos) {
            this(usuarioId, eventos, positivos, negativos, null);
        }
    }

    public interface Ranker {
        String nombre();

        List<String> rankear(Historial historial, int k);
    }

    public record Metricas(double hitAtK, double recallAtK, double mrr, double categoriasDistintas,
                           double marcasDistintas) {}

    public record Resultado(int k, int usuariosEvaluados, int usuariosOmitidos, int holdoutFueraDeCatalogo,
                            Map<String, Metricas> rankers) {}

    public static boolean esPositivo(RecomendacionEventoRegistrado e) {
        if (TIPOS_POSITIVOS.contains(e.tipo())) return true;
        return TIPO_IMPRESION.equals(e.tipo()) && e.dwellMs() != null && e.dwellMs() >= DWELL_POSITIVO_MS;
    }

    public static Resultado evaluar(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo, int k,
                                    RecommendationService servicio) {
        return evaluar(eventos, catalogo, k, servicio, ImageEmbeddingIndex.sinDatos());
    }

    public static Resultado evaluar(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo, int k,
                                    RecommendationService servicio, ImageEmbeddingIndex embeddings) {
        TextSimilarityIndex indice = new TextSimilarityIndex(catalogo);
        return evaluar(eventos, catalogo, k, List.of(new RankerActual(servicio, catalogo), new RankerTexto(indice),
                new RankerPerfil(servicio, catalogo, embeddings),
                new RankerMultifuente(servicio, catalogo, embeddings, indice)));
    }

    public static Resultado evaluar(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo, int k,
                                    List<Ranker> rankers) {
        Map<String, Product> porUrl = new HashMap<>();
        for (Product p : catalogo) porUrl.putIfAbsent(StringUtils.defaultString(p.url()), p);
        Set<String> enCatalogo = porUrl.keySet();

        Map<UUID, List<RecomendacionEventoRegistrado>> porUsuario = new LinkedHashMap<>();
        for (RecomendacionEventoRegistrado e : eventos) {
            porUsuario.computeIfAbsent(e.usuarioId(), u -> new ArrayList<>()).add(e);
        }

        Map<String, Acumulador> acumuladores = new LinkedHashMap<>();
        for (Ranker r : rankers) acumuladores.put(r.nombre(), new Acumulador(porUrl));
        int evaluados = 0;
        int omitidos = 0;
        int fueraDeCatalogo = 0;

        for (Map.Entry<UUID, List<RecomendacionEventoRegistrado>> usuario : porUsuario.entrySet()) {
            Corte corte = cortar(usuario.getKey(), usuario.getValue());
            if (corte == null) {
                omitidos++;
                continue;
            }
            evaluados++;
            for (String url : corte.holdout) if (!enCatalogo.contains(url)) fueraDeCatalogo++;
            for (Ranker r : rankers) {
                acumuladores.get(r.nombre()).agregar(r.rankear(corte.historial, k), corte.holdout, k);
            }
        }

        Map<String, Metricas> metricas = new LinkedHashMap<>();
        for (Map.Entry<String, Acumulador> a : acumuladores.entrySet()) {
            metricas.put(a.getKey(), a.getValue().metricas(evaluados));
        }
        return new Resultado(k, evaluados, omitidos, fueraDeCatalogo, metricas);
    }

    private record Corte(Historial historial, List<String> holdout) {}

    private static Corte cortar(UUID usuarioId, List<RecomendacionEventoRegistrado> eventos) {
        List<RecomendacionEventoRegistrado> ordenados = new ArrayList<>(eventos);
        ordenados.sort(Comparator.comparing(RecomendacionEventoRegistrado::ocurridoEn));

        Map<String, Instant> primeraVez = new LinkedHashMap<>();
        for (RecomendacionEventoRegistrado e : ordenados) {
            if (esPositivo(e) && StringUtils.isNotBlank(e.url())) primeraVez.putIfAbsent(e.url(), e.ocurridoEn());
        }
        List<String> positivas = new ArrayList<>(primeraVez.keySet());
        int tamanioHoldout = Math.max(1, positivas.size() / DIVISOR_HOLDOUT);
        if (positivas.size() <= tamanioHoldout) return null;
        List<String> holdout = positivas.subList(positivas.size() - tamanioHoldout, positivas.size());
        Instant corte = primeraVez.get(holdout.get(0));

        List<RecomendacionEventoRegistrado> historia = new ArrayList<>();
        Set<String> positivos = new LinkedHashSet<>();
        Set<String> negativos = new LinkedHashSet<>();
        for (RecomendacionEventoRegistrado e : ordenados) {
            if (!e.ocurridoEn().isBefore(corte)) break;
            historia.add(e);
            if (esPositivo(e) && StringUtils.isNotBlank(e.url())) positivos.add(e.url());
            if (TIPO_DISLIKE.equals(e.tipo()) && StringUtils.isNotBlank(e.url())) negativos.add(e.url());
        }
        if (positivos.isEmpty()) return null;
        return new Corte(new Historial(usuarioId, historia, positivos, negativos, corte), List.copyOf(holdout));
    }

    private static final class Acumulador {
        private final Map<String, Product> porUrl;
        private int usuariosConHit;
        private double sumaCategorias;
        private double sumaMarcas;
        private double sumaRecall;
        private double sumaMrr;

        Acumulador(Map<String, Product> porUrl) {
            this.porUrl = porUrl;
        }

        private void diversidad(List<String> ranking, int limite) {
            Set<String> categorias = new HashSet<>();
            Set<String> marcas = new HashSet<>();
            for (int i = 0; i < limite; i++) {
                Product p = porUrl.get(ranking.get(i));
                if (p == null) continue;
                if (StringUtils.isNotBlank(p.categoria())) categorias.add(p.categoria().trim().toLowerCase());
                if (StringUtils.isNotBlank(p.marca())) marcas.add(p.marca().trim().toLowerCase());
            }
            sumaCategorias += categorias.size();
            sumaMarcas += marcas.size();
        }

        void agregar(List<String> ranking, List<String> holdout, int k) {
            Set<String> objetivo = new HashSet<>(holdout);
            int hits = 0;
            int primero = 0;
            int limite = Math.min(k, ranking.size());
            diversidad(ranking, limite);
            for (int i = 0; i < limite; i++) {
                if (!objetivo.contains(ranking.get(i))) continue;
                hits++;
                if (primero == 0) primero = i + 1;
            }
            if (hits > 0) usuariosConHit++;
            sumaRecall += (double) hits / holdout.size();
            if (primero > 0) sumaMrr += 1.0 / primero;
        }

        Metricas metricas(int usuarios) {
            if (usuarios == 0) return new Metricas(0, 0, 0, 0, 0);
            return new Metricas((double) usuariosConHit / usuarios, sumaRecall / usuarios, sumaMrr / usuarios,
                    sumaCategorias / usuarios, sumaMarcas / usuarios);
        }
    }

    public static final class RankerActual implements Ranker {
        private final RecommendationService servicio;
        private final List<Product> catalogo;

        public RankerActual(RecommendationService servicio, List<Product> catalogo) {
            this.servicio = servicio;
            this.catalogo = catalogo;
        }

        @Override
        public String nombre() {
            return "actual";
        }

        @Override
        public List<String> rankear(Historial historial, int k) {
            var modelo = FeedbackModels.build(votos(historial), catalogo, Set.of());
            return topSinPositivos(servicio, catalogo, modelo, null, historial, k);
        }
    }

    private static List<OutfitItemRow> votos(Historial historial) {
        Map<String, Boolean> ultimoVoto = new HashMap<>();
        for (RecomendacionEventoRegistrado e : historial.eventos()) {
            if (StringUtils.isBlank(e.url())) continue;
            if (TIPO_LIKE.equals(e.tipo())) ultimoVoto.put(e.url(), true);
            if (TIPO_DISLIKE.equals(e.tipo())) ultimoVoto.put(e.url(), false);
        }
        List<OutfitItemRow> filas = new ArrayList<>();
        ultimoVoto.forEach((url, liked) -> filas.add(new OutfitItemRow(ESTILO_CATALOGO, url, liked, ESTILO_CATALOGO)));
        return filas;
    }

    private static List<String> topSinPositivos(RecommendationService servicio, List<Product> catalogo,
                                                OutfitService.FeedbackModel modelo, TasteProfile perfil,
                                                Historial historial, int k) {
        int necesarios = k + historial.positivos().size();
        List<Product> ranking = perfil == null
                ? servicio.rankPagina(catalogo, modelo, 0, necesarios, true).productos()
                : servicio.rankPagina(catalogo, modelo, perfil, 0, necesarios, true).productos();
        return sinPositivos(ranking, historial, k);
    }

    private static List<String> sinPositivos(List<Product> ranking, Historial historial, int k) {
        List<String> urls = new ArrayList<>(k);
        for (Product p : ranking) {
            if (urls.size() == k) break;
            if (!historial.positivos().contains(p.url())) urls.add(p.url());
        }
        return urls;
    }

    public static final class RankerPerfil implements Ranker {
        private final RecommendationService servicio;
        private final List<Product> catalogo;
        private final ImageEmbeddingIndex embeddings;

        public RankerPerfil(RecommendationService servicio, List<Product> catalogo) {
            this(servicio, catalogo, ImageEmbeddingIndex.sinDatos());
        }

        public RankerPerfil(RecommendationService servicio, List<Product> catalogo, ImageEmbeddingIndex embeddings) {
            this.servicio = servicio;
            this.catalogo = catalogo;
            this.embeddings = embeddings;
        }

        @Override
        public String nombre() {
            return "perfil";
        }

        @Override
        public List<String> rankear(Historial historial, int k) {
            Instant ahora = historial.corte() != null ? historial.corte() : ultimoEvento(historial);
            var perfil = TasteProfile.construir(historial.eventos(), catalogo, ahora, embeddings);
            var modelo = FeedbackModels.buildPorUrl(votos(historial), Set.of());
            return topSinPositivos(servicio, catalogo, modelo, perfil, historial, k);
        }
    }

    public static final class RankerTexto implements Ranker {
        private final TextSimilarityIndex indice;

        public RankerTexto(TextSimilarityIndex indice) {
            this.indice = indice;
        }

        @Override
        public String nombre() {
            return "texto";
        }

        @Override
        public List<String> rankear(Historial historial, int k) {
            Map<String, Double> pesos = new HashMap<>();
            for (String url : historial.negativos()) pesos.merge(url, PESO_NEGATIVO, Double::sum);
            for (String url : historial.positivos()) pesos.merge(url, PESO_POSITIVO, Double::sum);
            return indice.topK(indice.perfil(pesos), k, historial.positivos());
        }
    }

    public static final class RankerMultifuente implements Ranker {
        private final FeedReranker reranker;
        private final List<Product> catalogo;
        private final ImageEmbeddingIndex embeddings;
        private final TextSimilarityIndex texto;

        public RankerMultifuente(RecommendationService servicio, List<Product> catalogo,
                                 ImageEmbeddingIndex embeddings) {
            this(servicio, catalogo, embeddings, TextSimilarityIndex.sinDatos());
        }

        public RankerMultifuente(RecommendationService servicio, List<Product> catalogo,
                                 ImageEmbeddingIndex embeddings, TextSimilarityIndex texto) {
            this.reranker = new FeedReranker(servicio);
            this.catalogo = catalogo;
            this.embeddings = embeddings;
            this.texto = texto;
        }

        @Override
        public String nombre() {
            return "multifuente";
        }

        @Override
        public List<String> rankear(Historial historial, int k) {
            Instant ahora = historial.corte() != null ? historial.corte() : ultimoEvento(historial);
            var perfil = TasteProfile.construir(historial.eventos(), catalogo, ahora, embeddings);
            var modelo = FeedbackModels.buildPorUrl(votos(historial), Set.of());
            var solicitud = new FeedReranker.Solicitud(catalogo, catalogo, modelo, perfil, historial.usuarioId(),
                    ahora, true, true);
            int limite = FeedReranker.limite(0, k + historial.positivos().size(), catalogo.size());
            List<Product> ranking = reranker.rankear(solicitud, new FeedReranker.Adicionales(texto, null), limite)
                    .productos();
            return sinPositivos(ranking, historial, k);
        }
    }

    private static Instant ultimoEvento(Historial historial) {
        return historial.eventos().stream().map(RecomendacionEventoRegistrado::ocurridoEn)
                .max(Comparator.naturalOrder()).orElse(Instant.EPOCH);
    }
}

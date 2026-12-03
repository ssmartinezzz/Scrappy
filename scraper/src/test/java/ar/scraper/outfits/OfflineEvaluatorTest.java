package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.OfflineEvaluator.Historial;
import ar.scraper.outfits.OfflineEvaluator.Ranker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("OfflineEvaluator")
class OfflineEvaluatorTest {

    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");
    private static final String PREFIJO = "https://t/";

    private static RecomendacionEventoRegistrado ev(UUID u, String url, String tipo, Integer dwell, long segundos) {
        return new RecomendacionEventoRegistrado(u, PREFIJO + url, tipo, dwell, null, T0.plusSeconds(segundos));
    }

    private static List<RecomendacionEventoRegistrado> positivos(UUID u, String prefijo, int cantidad) {
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i = 1; i <= cantidad; i++) eventos.add(ev(u, prefijo + i, "like", null, i * 10L));
        return eventos;
    }

    private static Product producto(String url, String marca, String categoria) {
        return Product.builder()
                .sitio("TestSitio").nombre("Item " + url).precio(10000).url(PREFIJO + url)
                .imagenUrl("img").categoria(categoria).genero("hombre").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca(marca).rubro("indumentaria").gymrat(false).build();
    }

    private static final class Grabador implements Ranker {
        final Map<UUID, Historial> historiales = new HashMap<>();
        final Map<UUID, List<String>> respuestas;

        Grabador(Map<UUID, List<String>> respuestas) {
            this.respuestas = respuestas;
        }

        @Override
        public String nombre() {
            return "grabador";
        }

        @Override
        public List<String> rankear(Historial historial, int k) {
            historiales.put(historial.usuarioId(), historial);
            return respuestas.getOrDefault(historial.usuarioId(), List.of());
        }
    }

    private static List<String> urls(String... nombres) {
        return java.util.Arrays.stream(nombres).map(n -> PREFIJO + n).toList();
    }

    @Test
    @DisplayName("holdout is the last 20% of distinct positives, history strictly precedes it")
    void splitMath() {
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>(positivos(u, "p", 10));
        eventos.add(ev(u, "p9", "like", null, 500));
        Grabador g = new Grabador(Map.of());

        var r = OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(g));

        Historial h = g.historiales.get(u);
        assertThat(r.usuariosEvaluados()).isEqualTo(1);
        assertThat(h.positivos()).hasSize(8).contains(PREFIJO + "p1", PREFIJO + "p8")
                .doesNotContain(PREFIJO + "p9", PREFIJO + "p10");
        assertThat(h.eventos()).hasSize(8);
        assertThat(h.eventos()).allMatch(e -> e.ocurridoEn().isBefore(T0.plusSeconds(90)));
    }

    @Test
    @DisplayName("five positives leave exactly one holdout url, and fewer than five still leave one")
    void minimumHoldoutIsOne() {
        UUID cinco = UUID.randomUUID();
        UUID dos = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>(positivos(cinco, "c", 5));
        eventos.addAll(positivos(dos, "d", 2));
        Grabador g = new Grabador(Map.of());

        OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(g));

        assertThat(g.historiales.get(cinco).positivos()).hasSize(4);
        assertThat(g.historiales.get(dos).positivos()).containsExactly(PREFIJO + "d1");
    }

    @Test
    @DisplayName("a like after the cutoff never reaches the ranker")
    void noLeakage() {
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>(positivos(u, "p", 5));
        eventos.add(ev(u, "p5", "like", null, 1000));
        eventos.add(ev(u, "p4", "dislike", null, 1001));
        eventos.add(ev(u, "futuro-malo", "dislike", null, 1002));
        Grabador g = new Grabador(Map.of());

        OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(g));

        Historial h = g.historiales.get(u);
        assertThat(h.positivos()).containsExactly(PREFIJO + "p1", PREFIJO + "p2", PREFIJO + "p3", PREFIJO + "p4");
        assertThat(h.negativos()).isEmpty();
        assertThat(h.eventos()).hasSize(4).extracting(RecomendacionEventoRegistrado::tipo).containsOnly("like");
    }

    @Test
    @DisplayName("the actual ranker ignores likes recorded after the cutoff")
    void actualRankerIgnoresFutureLikes() {
        List<Product> catalogo = List.of(
                producto("a-adidas", "Adidas", "Remera"), producto("n-nike", "Nike", "Remera"),
                producto("p1", "Nike", "Remera"), producto("p2", "Puma", "Buzo"), producto("p3", "Puma", "Buzo"),
                producto("p4", "Puma", "Buzo"), producto("p5", "Puma", "Buzo"));
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> sinFuturo = new ArrayList<>(positivos(u, "p", 5));
        List<RecomendacionEventoRegistrado> conFuturo = new ArrayList<>(sinFuturo);
        conFuturo.add(ev(u, "p1", "dislike", null, 2000));
        var capturas = new ArrayList<List<String>>();
        Ranker actual = new OfflineEvaluator.RankerActual(new RecommendationService(), catalogo);
        Ranker espia = new Ranker() {
            public String nombre() { return "espia"; }
            public List<String> rankear(Historial h, int k) {
                List<String> ranking = actual.rankear(h, k);
                capturas.add(ranking);
                return ranking;
            }
        };

        OfflineEvaluator.evaluar(sinFuturo, catalogo, 3, List.of(espia));
        OfflineEvaluator.evaluar(conFuturo, catalogo, 3, List.of(espia));

        assertThat(capturas).hasSize(2);
        assertThat(capturas.get(1)).isEqualTo(capturas.get(0)).contains(PREFIJO + "n-nike");
    }

    @Test
    @DisplayName("users without history positives or without a holdout are skipped and counted")
    void skippedUsers() {
        UUID soloUno = UUID.randomUUID();
        UUID soloImpresionesCortas = UUID.randomUUID();
        UUID valido = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        eventos.add(ev(soloUno, "x", "like", null, 1));
        eventos.add(ev(soloImpresionesCortas, "x", "impresion", 1999, 1));
        eventos.add(ev(soloImpresionesCortas, "y", "dislike", null, 2));
        eventos.addAll(positivos(valido, "v", 3));
        Grabador g = new Grabador(Map.of());

        var r = OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(g));

        assertThat(r.usuariosEvaluados()).isEqualTo(1);
        assertThat(r.usuariosOmitidos()).isEqualTo(2);
        assertThat(g.historiales).containsOnlyKeys(valido);
    }

    @Test
    @DisplayName("a holdout url tied to the same instant as the history leaves no history and skips the user")
    void simultaneousPositivesLeaveNoHistory() {
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = List.of(ev(u, "a", "like", null, 5), ev(u, "b", "like", null, 5));

        var r = OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(new Grabador(Map.of())));

        assertThat(r.usuariosEvaluados()).isZero();
        assertThat(r.usuariosOmitidos()).isEqualTo(1);
    }

    @Test
    @DisplayName("impressions count as positive only from 2000 ms of dwell")
    void dwellThreshold() {
        UUID u = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = List.of(
                ev(u, "corta", "impresion", 1999, 1), ev(u, "justa", "impresion", 2000, 2),
                ev(u, "sinDwell", "impresion", null, 3), ev(u, "ver", "ver", null, 4),
                ev(u, "detalle", "detalle", null, 5), ev(u, "fav", "favorito", null, 6),
                ev(u, "ultimo", "like", null, 7));
        Grabador g = new Grabador(Map.of());

        OfflineEvaluator.evaluar(eventos, List.of(), 5, List.of(g));

        assertThat(g.historiales.get(u).positivos()).containsExactly(
                PREFIJO + "justa", PREFIJO + "ver", PREFIJO + "detalle", PREFIJO + "fav");
    }

    @Test
    @DisplayName("hit, recall and MRR match the values computed by hand")
    void metricValues() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        eventos.addAll(positivos(a, "a", 5));
        eventos.addAll(positivos(b, "b", 10));
        eventos.addAll(positivos(c, "c", 5));
        Map<UUID, List<String>> respuestas = Map.of(
                a, urls("x", "a5", "y"),
                b, urls("b10", "z", "w"),
                c, urls("x", "y", "z"));

        var r = OfflineEvaluator.evaluar(eventos, List.of(), 3, List.of(new Grabador(respuestas)));

        var m = r.rankers().get("grabador");
        assertThat(r.usuariosEvaluados()).isEqualTo(3);
        assertThat(m.hitAtK()).isCloseTo(2.0 / 3, within(1e-9));
        assertThat(m.recallAtK()).isCloseTo((1.0 + 0.5 + 0.0) / 3, within(1e-9));
        assertThat(m.mrr()).isCloseTo((0.5 + 1.0 + 0.0) / 3, within(1e-9));
    }

    @Test
    @DisplayName("only the first k urls of a ranking count")
    void kBoundary() {
        UUID a = UUID.randomUUID();
        Map<UUID, List<String>> respuestas = Map.of(a, urls("x", "a5"));
        List<RecomendacionEventoRegistrado> eventos = positivos(a, "a", 5);

        var k1 = OfflineEvaluator.evaluar(eventos, List.of(), 1, List.of(new Grabador(respuestas)));
        var k2 = OfflineEvaluator.evaluar(eventos, List.of(), 2, List.of(new Grabador(respuestas)));

        assertThat(k1.rankers().get("grabador").hitAtK()).isZero();
        assertThat(k1.rankers().get("grabador").mrr()).isZero();
        assertThat(k2.rankers().get("grabador").hitAtK()).isEqualTo(1.0);
        assertThat(k2.rankers().get("grabador").mrr()).isEqualTo(0.5);
    }

    @Test
    @DisplayName("no events yields zeroed metrics")
    void noEvents() {
        var r = OfflineEvaluator.evaluar(List.of(), List.of(), 24, List.of(new Grabador(Map.of())));

        assertThat(r.usuariosEvaluados()).isZero();
        assertThat(r.usuariosOmitidos()).isZero();
        assertThat(r.rankers().get("grabador")).isEqualTo(new OfflineEvaluator.Metricas(0, 0, 0, 0, 0));
    }

    @Test
    @DisplayName("holdout urls absent from the catalog are counted and can never hit")
    void holdoutOutsideTheCatalog() {
        UUID a = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = positivos(a, "a", 5);
        List<Product> catalogo = List.of(producto("a1", "M", "C"));

        var r = OfflineEvaluator.evaluar(eventos, catalogo, 3, List.of(new Grabador(Map.of())));

        assertThat(r.holdoutFueraDeCatalogo()).isEqualTo(1);
        var enCatalogo = OfflineEvaluator.evaluar(eventos, List.of(producto("a5", "M", "C")), 3,
                List.of(new Grabador(Map.of())));
        assertThat(enCatalogo.holdoutFueraDeCatalogo()).isZero();
    }

    @Test
    @DisplayName("the text ranker recovers a similar holdout item and never returns history positives")
    void textRankerEndToEnd() {
        UUID u = UUID.randomUUID();
        List<Product> catalogo = List.of(
                producto("p1", "Nike", "Zapatilla"), producto("p2", "Nike", "Zapatilla"),
                producto("p3", "Nike", "Zapatilla"), producto("p4", "Nike", "Zapatilla"),
                producto("p5", "Nike", "Zapatilla"), producto("otro", "Ikea", "Heladera"));
        List<RecomendacionEventoRegistrado> eventos = positivos(u, "p", 5);
        var texto = new OfflineEvaluator.RankerTexto(new TextSimilarityIndex(catalogo));
        var capturado = new ArrayList<List<String>>();
        Ranker espia = new Ranker() {
            public String nombre() { return "texto"; }
            public List<String> rankear(Historial h, int k) {
                var ranking = texto.rankear(h, k);
                capturado.add(ranking);
                return ranking;
            }
        };

        var r = OfflineEvaluator.evaluar(eventos, catalogo, 3, List.of(espia));

        assertThat(capturado.get(0)).first().isEqualTo(PREFIJO + "p5");
        assertThat(capturado.get(0)).doesNotContain(PREFIJO + "p1", PREFIJO + "p4");
        assertThat(r.rankers().get("texto").hitAtK()).isEqualTo(1.0);
        assertThat(r.rankers().get("texto").mrr()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("the actual ranker boosts liked brand+category, vetoes disliked ones and excludes history positives")
    void actualRankerUsesHistoryFeedback() {
        Product liked = producto("liked", "Nike", "Remera");
        Product hermano = producto("n-hermano", "Nike", "Remera");
        Product otro = producto("a-otro", "Adidas", "Remera");
        Product vetado = producto("vetado", "Puma", "Buzo");
        var actual = new OfflineEvaluator.RankerActual(new RecommendationService(),
                List.of(liked, hermano, otro, vetado));
        UUID u = UUID.randomUUID();

        var sinFeedback = actual.rankear(new Historial(u, List.of(), Set.of(), Set.of()), 10);
        var conLike = actual.rankear(new Historial(u, List.of(ev(u, "liked", "like", null, 1)),
                Set.of(PREFIJO + "liked"), Set.of()), 10);
        var conDislike = actual.rankear(new Historial(u, List.of(ev(u, "vetado", "dislike", null, 1)),
                Set.of(), Set.of(PREFIJO + "vetado")), 10);
        var acotado = actual.rankear(new Historial(u, List.of(), Set.of(), Set.of()), 1);

        assertThat(sinFeedback).hasSize(4).containsSubsequence(PREFIJO + "a-otro", PREFIJO + "n-hermano");
        assertThat(conLike).doesNotContain(PREFIJO + "liked").startsWith(PREFIJO + "n-hermano");
        assertThat(conDislike).doesNotContain(PREFIJO + "vetado").hasSize(3);
        assertThat(acotado).hasSize(1);
    }

    @Test
    @DisplayName("intra-list diversity averages distinct categories and brands in the top-k per user")
    void diversityMetric() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        eventos.addAll(positivos(a, "a", 5));
        eventos.addAll(positivos(b, "b", 5));
        List<Product> catalogo = List.of(
                producto("x1", "Nike", "Buzo"), producto("x2", "nike ", "buzo"), producto("x3", "Puma", "Remera"),
                producto("y1", "Nike", "Buzo"), producto("y2", "Adidas", "Remera"), producto("y3", "Puma", "Gorra"),
                producto("y4", "", "Gorra"));
        Map<UUID, List<String>> respuestas = Map.of(
                a, urls("x1", "x2", "x3", "ausente"),
                b, urls("y1", "y2", "y3", "y4"));

        var r = OfflineEvaluator.evaluar(eventos, catalogo, 4, List.of(new Grabador(respuestas)));

        var m = r.rankers().get("grabador");
        assertThat(m.categoriasDistintas()).isCloseTo((2.0 + 3.0) / 2, within(1e-9));
        assertThat(m.marcasDistintas()).isCloseTo((2.0 + 3.0) / 2, within(1e-9));
    }

    @Test
    @DisplayName("the multifuente ranker excludes history positives and answers at most k urls")
    void multifuenteRanker() {
        List<Product> catalogo = new ArrayList<>();
        for (int i = 1; i <= 40; i++) catalogo.add(producto("p" + i, "M" + (i % 9), "C" + (i % 7)));
        UUID u = UUID.randomUUID();
        var historial = new Historial(u, List.of(ev(u, "p1", "like", null, 1)), Set.of(PREFIJO + "p1"), Set.of());
        var ranker = new OfflineEvaluator.RankerMultifuente(new RecommendationService(), catalogo,
                ImageEmbeddingIndex.sinDatos());

        var ranking = ranker.rankear(historial, 10);

        assertThat(ranker.nombre()).isEqualTo("multifuente");
        assertThat(ranking).hasSize(10).doesNotContain(PREFIJO + "p1").doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("the default evaluation wires the four rankers under their names")
    void defaultRankers() {
        UUID u = UUID.randomUUID();
        List<Product> catalogo = List.of(producto("p1", "Nike", "Zapatilla"), producto("p5", "Nike", "Zapatilla"));

        var r = OfflineEvaluator.evaluar(positivos(u, "p", 5), catalogo, 5, new RecommendationService());

        assertThat(r.rankers()).containsOnlyKeys("actual", "texto", "perfil", "multifuente");
        assertThat(r.k()).isEqualTo(5);
    }

    @Test
    @DisplayName("the perfil ranker lifts the liked category, excludes history positives and a disliked url only")
    void perfilRankerUsesTheProfile() {
        List<Product> catalogo = List.of(
                producto("p1", "Nike", "Zapatilla"), producto("buzo", "Puma", "Buzo"),
                producto("zap", "Otra", "Zapatilla"), producto("vetado", "Nike", "Zapatilla"));
        UUID u = UUID.randomUUID();
        var eventos = List.of(ev(u, "p1", "like", null, 1), ev(u, "vetado", "dislike", null, 2));
        var historial = new Historial(u, eventos, Set.of(PREFIJO + "p1"), Set.of(PREFIJO + "vetado"),
                T0.plusSeconds(10));
        var perfil = new OfflineEvaluator.RankerPerfil(new RecommendationService(), catalogo);

        var ranking = perfil.rankear(historial, 10);

        assertThat(perfil.nombre()).isEqualTo("perfil");
        assertThat(ranking).doesNotContain(PREFIJO + "p1", PREFIJO + "vetado");
        assertThat(ranking).containsExactlyInAnyOrder(PREFIJO + "buzo", PREFIJO + "zap");
    }

    @Test
    @DisplayName("the perfil ranker works without a cutoff and with an empty history")
    void perfilRankerFallbacks() {
        List<Product> catalogo = List.of(producto("a", "Nike", "Zapatilla"));
        UUID u = UUID.randomUUID();
        var perfil = new OfflineEvaluator.RankerPerfil(new RecommendationService(), catalogo);

        assertThat(perfil.rankear(new Historial(u, List.of(), Set.of(), Set.of()), 5)).containsExactly(PREFIJO + "a");
        assertThat(perfil.rankear(new Historial(u, List.of(ev(u, "a", "like", null, 1)),
                Set.of(PREFIJO + "a"), Set.of()), 5)).isEmpty();
    }
}

package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.CasosDeRasgosPorFamilia.Caso;
import ar.scraper.outfits.OfflineEvaluator.Metricas;
import ar.scraper.outfits.OfflineEvaluator.Ranker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Offline evaluation over fixtures: typed traits recover the held-out product that the base traits cannot tell apart")
class EvaluacionOfflineDeRasgosTest {

    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000077");
    private static final int POR_VARIANTE = 10;
    private static final int LIKES = 5;

    static Stream<Caso> casos() {
        return CasosDeRasgosPorFamilia.todos().stream().filter(Caso::separaLaLineaBase);
    }

    private static List<Product> catalogo(Caso caso) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < POR_VARIANTE; i++) lista.add(caso.producto(caso.otro(), "otro", i));
        for (int i = 0; i < POR_VARIANTE; i++) lista.add(caso.producto(caso.gustado(), "gustado", i));
        return lista;
    }

    private static List<RecomendacionEventoRegistrado> likes(List<Product> catalogo) {
        List<Product> gustados = catalogo.subList(POR_VARIANTE, POR_VARIANTE + LIKES);
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i = 0; i < gustados.size(); i++) {
            eventos.add(new RecomendacionEventoRegistrado(USUARIO, gustados.get(i).url(), "like", null, null,
                    T0.plusSeconds(10L * (i + 1))));
        }
        return eventos;
    }

    private static Metricas metricas(List<Product> catalogo, List<ExtractorDeRasgos> extractores, int k) {
        Ranker ranker = new OfflineEvaluator.RankerTexto(new TextSimilarityIndex(catalogo, extractores));
        var resultado = OfflineEvaluator.evaluar(likes(catalogo), catalogo, k, List.of(ranker));
        assertThat(resultado.usuariosEvaluados()).isEqualTo(1);
        return resultado.rankers().get("texto");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    @DisplayName("typed traits find the held-out like in the first page; the base traits tie it with the other variant")
    void lasEtiquetasTipadasRecuperanElHoldout(Caso caso) {
        List<Product> catalogo = catalogo(caso);
        int k = POR_VARIANTE - LIKES + 1;
        TextSimilarityIndex base = new TextSimilarityIndex(catalogo,
                List.of(new RasgosBase(), new RasgosCapacidad()));
        assertThat(base.vectorDe(catalogo.get(0).url()).keySet())
                .isEqualTo(base.vectorDe(catalogo.get(POR_VARIANTE).url()).keySet());

        Metricas conTipados = metricas(catalogo,
                List.of(new RasgosBase(), new RasgosCapacidad(), new RasgosDeAtributos()), k);
        Metricas sinTipados = metricas(catalogo, List.of(new RasgosBase(), new RasgosCapacidad()), k);

        assertThat(conTipados.hitAtK()).isEqualTo(1.0);
        assertThat(conTipados.recallAtK()).isEqualTo(1.0);
        assertThat(conTipados.mrr()).isGreaterThan(sinTipados.mrr());
        assertThat(sinTipados.hitAtK()).isEqualTo(0.0);
    }
}

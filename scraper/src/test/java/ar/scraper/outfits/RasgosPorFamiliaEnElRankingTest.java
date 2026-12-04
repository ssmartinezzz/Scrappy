package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.CasosDeRasgosPorFamilia.Caso;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Typed attributes steer the feed: two products that differ only in an attribute rank by what the user liked")
class RasgosPorFamiliaEnElRankingTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final int POR_VARIANTE = 30;
    private final RecommendationService servicio = new RecommendationService();

    static Stream<Caso> casos() {
        return CasosDeRasgosPorFamilia.todos().stream();
    }

    private static List<Product> catalogo(Caso caso) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < POR_VARIANTE; i++) {
            lista.add(caso.producto(caso.otro(), "otro", i));
            lista.add(caso.producto(caso.gustado(), "gustado", i));
        }
        return lista;
    }

    private static int posicion(List<Product> orden, Product p) {
        return orden.indexOf(p);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    @DisplayName("a like to one variant lifts every other product with the same attribute above the one with another value")
    void elLikeSubeALaVarianteGustada(Caso caso) {
        List<Product> catalogo = catalogo(caso);
        Product gusta = catalogo.stream().filter(p -> p.atributos().equals(caso.gustado())).findFirst().orElseThrow();
        var like = new RecomendacionEventoRegistrado(USUARIO, gusta.url(), "like", null, null, AHORA);
        var base = TasteProfile.construir(List.of(like), catalogo, AHORA);
        var texto = CandidateSources.Texto.de(new TextSimilarityIndex(catalogo), base);
        assertThat(texto).isNotNull();
        TasteProfile perfil = texto.aplicar(base);

        List<Product> orden = servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(), perfil, 0,
                catalogo.size(), true).productos();
        List<Product> gustados = catalogo.stream()
                .filter(p -> p.atributos().equals(caso.gustado()) && p != gusta).toList();
        List<Product> otros = catalogo.stream().filter(p -> p.atributos().equals(caso.otro())).toList();

        int peorGustado = gustados.stream().mapToInt(p -> posicion(orden, p)).max().orElseThrow();
        int mejorOtro = otros.stream().mapToInt(p -> posicion(orden, p)).min().orElseThrow();
        assertThat(peorGustado).isLessThan(mejorOtro);
        for (Product p : gustados) assertThat(perfil.afinidad(p)).isGreaterThan(perfil.afinidad(otros.get(0)));
    }
}

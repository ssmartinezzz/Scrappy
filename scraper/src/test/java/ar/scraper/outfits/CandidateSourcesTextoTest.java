package ar.scraper.outfits;

import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("CandidateSources — text source and precomputed base")
class CandidateSourcesTextoTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final String[] PALABRAS = {"algodon", "lino", "denim", "cuero", "lana", "seda", "nylon", "jean",
            "gamuza", "tela", "oversize", "slim", "clasico", "deportivo"};
    private final RecommendationService servicio = new RecommendationService();
    private final CandidateSources fuentes = new CandidateSources(servicio);

    private static Product producto(int i, int categorias) {
        String palabra = PALABRAS[i % PALABRAS.length] + " " + PALABRAS[(i * 3 + 1) % PALABRAS.length];
        int scoreP = (i * 7) % 100;
        return Product.builder()
                .sitio("S" + (i % 4)).nombre("Prenda " + palabra + " " + i).precio(1000)
                .url(String.format("https://t/%05d", i)).imagenUrl("img" + i).categoria("C" + (i % categorias))
                .genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca("M" + (i % 11)).rubro("indumentaria").build();
    }

    private static List<Product> catalogo(int n, int categorias) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) lista.add(producto(i, categorias));
        return lista;
    }

    private static TasteProfile perfil(List<Product> productos, String tipo, int... indices) {
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i : indices) {
            eventos.add(new RecomendacionEventoRegistrado(UUID.randomUUID(), productos.get(i).url(), tipo, null, null,
                    AHORA));
        }
        return TasteProfile.construir(eventos, productos, AHORA);
    }

    private static OutfitService.FeedbackModel modelo(Set<String> excluidas, Set<String> categorias) {
        List<OutfitItemRow> filas = new ArrayList<>();
        for (String url : excluidas) filas.add(new OutfitItemRow("catalog", url, false, "catalog"));
        return FeedbackModels.buildPorUrl(filas, categorias);
    }

    private CandidateSources.Pool referencia(List<Product> productos, OutfitService.FeedbackModel modelo,
                                             TasteProfile perfil, TextSimilarityIndex indice) {
        boolean hayTexto = CandidateSources.Texto.de(indice, perfil) != null;
        double[] pesos = CandidateSources.pesos(!perfil.vacio(), false, hayTexto);
        Map<String, Double> puntajes = new LinkedHashMap<>();
        Map<String, Product> porClave = new LinkedHashMap<>();
        var tendencia = servicio.rankPagina(productos, modelo, TasteProfile.sinDatos(), 0,
                CandidateSources.K_TENDENCIA, true);
        acumular(puntajes, porClave, tendencia.productos(), CandidateSources.K_TENDENCIA, pesos[3]);
        if (!perfil.vacio()) {
            acumular(puntajes, porClave, servicio.rankPagina(productos, modelo, perfil, 0, CandidateSources.K_PERFIL,
                    true).productos(), CandidateSources.K_PERFIL, pesos[0]);
        }
        if (hayTexto) {
            double[] texto = indice.puntuar(indice.perfil(perfil.pesosTexto()));
            List<Product> ranking = productos.stream()
                    .filter(p -> RecommendationService.admitido(p, modelo) && indice.puntaje(texto, p.url()) > 0)
                    .sorted(Comparator.comparingDouble((Product p) -> -indice.puntaje(texto, p.url()))
                            .thenComparingInt((Product p) -> p.ml().scoreP())
                            .thenComparing(Product::url))
                    .limit(CandidateSources.K_TEXTO).toList();
            acumular(puntajes, porClave, ranking, CandidateSources.K_TEXTO, pesos[2]);
        }
        List<CandidateSources.Candidato> lista = new ArrayList<>();
        puntajes.forEach((clave, puntaje) -> lista.add(new CandidateSources.Candidato(porClave.get(clave), puntaje)));
        lista.sort(Comparator.comparingDouble(CandidateSources.Candidato::puntaje).reversed()
                .thenComparing(c -> CandidateSources.clave(c.producto())));
        return new CandidateSources.Pool(lista, tendencia.total(), List.of());
    }

    private static void acumular(Map<String, Double> puntajes, Map<String, Product> porClave, List<Product> ranking,
                                 int k, double peso) {
        for (int i = 0; i < ranking.size(); i++) {
            String clave = CandidateSources.clave(ranking.get(i));
            porClave.putIfAbsent(clave, ranking.get(i));
            puntajes.merge(clave, peso * (1.0 - (double) i / k), Double::sum);
        }
    }

    private static void assertMismoPool(CandidateSources.Pool real, CandidateSources.Pool esperado) {
        assertThat(real.total()).isEqualTo(esperado.total());
        assertThat(real.candidatos()).hasSameSizeAs(esperado.candidatos());
        for (int i = 0; i < real.candidatos().size(); i++) {
            assertThat(real.candidatos().get(i).producto()).isSameAs(esperado.candidatos().get(i).producto());
            assertThat(real.candidatos().get(i).puntaje()).isEqualTo(esperado.candidatos().get(i).puntaje());
        }
    }

    @Test
    @DisplayName("weights with the text source are 0.5/0.2/0.15/0.15 renormalized over the sources present")
    void weightsWithText() {
        double[] todos = CandidateSources.pesos(true, true, true);
        assertThat(todos[0]).isCloseTo(0.5, within(1e-12));
        assertThat(todos[1]).isCloseTo(0.2, within(1e-12));
        assertThat(todos[2]).isCloseTo(0.15, within(1e-12));
        assertThat(todos[3]).isCloseTo(0.15, within(1e-12));
        double[] sinVisual = CandidateSources.pesos(true, false, true);
        assertThat(sinVisual[0]).isCloseTo(0.5 / 0.8, within(1e-12));
        assertThat(sinVisual[1]).isZero();
        assertThat(sinVisual[2]).isCloseTo(0.15 / 0.8, within(1e-12));
        assertThat(sinVisual[3]).isCloseTo(0.15 / 0.8, within(1e-12));
        assertThat(sinVisual[0] + sinVisual[2] + sinVisual[3]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    @DisplayName("without text the weights are exactly the previous three-source ones")
    void weightsWithoutTextAreThePreviousOnes() {
        double[] anterior = CandidateSources.pesos(true, true);
        double[] sinTexto = CandidateSources.pesos(true, true, false);

        assertThat(sinTexto).containsExactly(anterior[0], anterior[1], 0.0, anterior[2]);
    }

    @Test
    @DisplayName("the fused pass with the text source equals a straightforward four-step reference")
    void fusedEqualsReference() {
        List<Product> productos = catalogo(1500, 5);
        var indice = new TextSimilarityIndex(productos);
        var perfil = perfil(productos, "like", 3, 17, 40, 41, 300);
        var modelo = modelo(Set.of(productos.get(5).url(), productos.get(6).url()), Set.of("C4"));

        var real = fuentes.generar(productos, modelo, perfil, true, null, CandidateSources.Texto.de(indice, perfil),
                null);

        assertMismoPool(real, referencia(productos, modelo, perfil, indice));
        assertThat(CandidateSources.Texto.de(indice, perfil)).isNotNull();
    }

    @Test
    @DisplayName("an empty or absent text index yields exactly the previous pool")
    void emptyIndexIsThePreviousPool() {
        List<Product> productos = catalogo(900, 5);
        var perfil = perfil(productos, "like", 3, 17, 40);
        var modelo = OutfitService.FeedbackModel.empty();

        var sinTexto = fuentes.generar(productos, modelo, perfil, true);
        var conVacio = fuentes.generar(productos, modelo, perfil, true, null,
                CandidateSources.Texto.de(TextSimilarityIndex.sinDatos(), perfil), null);
        var conNulo = fuentes.generar(productos, modelo, perfil, true, null,
                CandidateSources.Texto.de(null, perfil), null);

        assertMismoPool(conVacio, sinTexto);
        assertMismoPool(conNulo, sinTexto);
        assertMismoPool(sinTexto, referencia(productos, modelo, perfil, TextSimilarityIndex.sinDatos()));
    }

    @Test
    @DisplayName("the text source needs positive mass: dislikes only, or no profile, switch it off")
    void textNeedsPositiveMass() {
        List<Product> productos = catalogo(200, 5);
        var indice = new TextSimilarityIndex(productos);

        assertThat(CandidateSources.Texto.de(indice, perfil(productos, "dislike", 1, 2))).isNull();
        assertThat(CandidateSources.Texto.de(indice, TasteProfile.sinDatos())).isNull();
        assertThat(CandidateSources.Texto.de(indice, null)).isNull();
        assertThat(CandidateSources.Texto.de(indice, perfil(productos, "like", 1))).isNotNull();
    }

    @Test
    @DisplayName("a text source with no term in common with the catalog is off, not an empty heap offer")
    void textWithoutOverlapIsOff() {
        List<Product> productos = catalogo(100, 5);
        var indice = new TextSimilarityIndex(catalogo(100, 5));
        List<Product> otro = List.of(Product.builder().sitio("S").nombre("zzzz qqqq").precio(1).url("https://x/1")
                .categoria("Zzz").talles(List.of()).build());
        var perfilAjeno = TasteProfile.construir(List.of(new RecomendacionEventoRegistrado(UUID.randomUUID(),
                "https://x/1", "like", null, null, AHORA)), otro, AHORA);

        var texto = CandidateSources.Texto.de(indice, perfilAjeno);
        var pool = fuentes.generar(productos, null, perfilAjeno, true, null, texto, null);

        assertThat(texto).isNull();
        assertThat(pool.candidatos()).isNotEmpty();
    }

    @Test
    @DisplayName("the text source adds candidates the other sources miss")
    void textAddsCandidates() {
        List<Product> productos = catalogo(1500, 5);
        var indice = new TextSimilarityIndex(productos);
        var perfil = perfil(productos, "like", 3, 17, 40);
        var modelo = OutfitService.FeedbackModel.empty();

        var con = fuentes.generar(productos, modelo, perfil, true, null, CandidateSources.Texto.de(indice, perfil),
                null);
        var sin = fuentes.generar(productos, modelo, perfil, true);

        assertThat(con.candidatos().size()).isGreaterThanOrEqualTo(sin.candidatos().size());
        assertThat(con.productos()).isNotEqualTo(sin.productos());
    }

    @Test
    @DisplayName("the precomputed base gives the same pool as recomputing it, for any user exclusions")
    void baseEqualsRecomputation() {
        List<Product> productos = catalogo(1500, 6);
        var perfil = perfil(productos, "like", 3, 17, 40);
        var base = fuentes.baseTendencia(productos, true);
        Set<String> top = Set.copyOf(base.ordenados().subList(0, 50).stream().map(Product::url).toList());
        List<OutfitService.FeedbackModel> modelos = List.of(
                OutfitService.FeedbackModel.empty(),
                modelo(top, Set.of()),
                modelo(Set.of(), Set.of("C0")),
                modelo(top, Set.of("C1", "C2")),
                modelo(Set.of(), Set.of("C0", "C1", "C2", "C3", "C4")));

        assertThat(base.completa()).isFalse();
        for (var modelo : modelos) {
            assertMismoPool(fuentes.generar(productos, modelo, perfil, true, null, null, base),
                    fuentes.generar(productos, modelo, perfil, true));
            assertMismoPool(fuentes.generar(productos, modelo, TasteProfile.sinDatos(), true, null, null, base),
                    fuentes.generar(productos, modelo, TasteProfile.sinDatos(), true));
        }
    }

    @Test
    @DisplayName("a complete base (small catalog) is exact too, and a non-grouped tie-break matches")
    void completeBaseIsExact() {
        List<Product> productos = catalogo(300, 4);
        for (boolean agrupado : new boolean[]{true, false}) {
            var base = fuentes.baseTendencia(productos, agrupado);
            var modelo = modelo(Set.of(productos.get(1).url(), productos.get(2).url()), Set.of("C3"));

            assertThat(base.completa()).isTrue();
            assertMismoPool(fuentes.generar(productos, modelo, TasteProfile.sinDatos(), agrupado, null, null, base),
                    fuentes.generar(productos, modelo, TasteProfile.sinDatos(), agrupado));
        }
    }

    @Test
    @DisplayName("the base keeps the top K_BASE eligible products and flags truncation")
    void baseShape() {
        var grande = fuentes.baseTendencia(catalogo(1500, 4), true);
        var chico = fuentes.baseTendencia(catalogo(50, 4), true);

        assertThat(grande.ordenados()).hasSize(CandidateSources.K_BASE);
        assertThat(grande.completa()).isFalse();
        assertThat(chico.ordenados()).hasSize(50);
        assertThat(chico.completa()).isTrue();
    }
}

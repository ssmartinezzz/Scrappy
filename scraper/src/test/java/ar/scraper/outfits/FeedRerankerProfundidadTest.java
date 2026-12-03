package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeedReranker — depth independence")
class FeedRerankerProfundidadTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private final FeedReranker reranker = new FeedReranker(new RecommendationService());

    private static List<Product> catalogo(int n) {
        String[] palabras = {"algodon", "lino", "denim", "cuero", "lana", "seda", "nylon", "jean", "gamuza"};
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int scoreP = (i * 37) % 100;
            lista.add(Product.builder().sitio("S" + (i / 15) % 6)
                    .nombre("Prenda " + palabras[i % 9] + " " + palabras[(i * 5 + 2) % 9] + " " + i).precio(1000)
                    .url(String.format("https://t/%05d", i)).imagenUrl("img" + i).categoria("C" + (i / 30) % 8)
                    .genero("hombre").talles(List.of())
                    .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                    .marca("M" + (i / 20) % 12).rubro("indumentaria").build());
        }
        return lista;
    }

    private static TasteProfile perfil(List<Product> productos) {
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i : new int[]{4, 13, 33, 34, 19, 20}) {
            eventos.add(new RecomendacionEventoRegistrado(USUARIO, productos.get(i).url(), "like", null, null, AHORA));
        }
        return TasteProfile.construir(eventos, productos, AHORA);
    }

    private FeedReranker.Solicitud solicitud(List<Product> productos) {
        return new FeedReranker.Solicitud(productos, productos, OutfitService.FeedbackModel.empty(), perfil(productos),
                USUARIO, AHORA, true, true);
    }

    @Test
    @DisplayName("a deeper ranking starts with the exact shallower one, so a cached deep feed slices into any page")
    void deeperRankingKeepsThePrefix() {
        for (int n : new int[]{40, 700, 3000}) {
            List<Product> productos = catalogo(n);
            var texto = new TextSimilarityIndex(productos);
            var s = solicitud(productos);
            var extra = new FeedReranker.Adicionales(texto, reranker.baseTendencia(productos, true));
            var profundo = reranker.rankear(s, extra, FeedReranker.limite(0, 240, n));

            for (int paginas : new int[]{1, 2, 5, 10}) {
                int limite = FeedReranker.limite(0, paginas * 24, n);
                var corto = reranker.rankear(s, extra, limite);

                assertThat(profundo.productos().subList(0, Math.min(limite, profundo.productos().size())))
                        .as("n=%d limite=%d", n, limite)
                        .containsExactlyElementsOf(corto.productos());
                assertThat(profundo.total()).isEqualTo(corto.total());
            }
        }
    }

    @Test
    @DisplayName("pagina is the slice of rankear")
    void paginaIsASlice() {
        List<Product> productos = catalogo(700);
        var s = solicitud(productos);

        var pagina = reranker.pagina(s, 48, 24);

        assertThat(pagina.productos()).containsExactlyElementsOf(
                reranker.rankear(s, FeedReranker.Adicionales.NINGUNO, 72).productos().subList(48, 72));
    }

    @Test
    @DisplayName("text index and precomputed base do not change the page when the text vector is absent")
    void baseAndEmptyTextAreTransparent() {
        List<Product> productos = catalogo(700);
        var s = solicitud(productos);
        var sin = reranker.pagina(s, 0, 48).productos();
        var extra = new FeedReranker.Adicionales(TextSimilarityIndex.sinDatos(),
                reranker.baseTendencia(productos, true));
        var con = FeedReranker.recortar(reranker.rankear(s, extra, 48), 0, 48).productos();

        assertThat(con).containsExactlyElementsOf(sin);
    }
}

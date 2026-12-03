package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RecommendationService — embedding bound pruning")
class RecommendationServicePodaTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final int DIM = 48;
    private static final int PRODUCTOS = 900;
    private static final double AMPLITUD = 0.75;
    private final RecommendationService servicio = new RecommendationService();

    private static final class Escenario {
        final List<Product> catalogo = new ArrayList<>();
        final ImageEmbeddingIndex indice;
        final TasteProfile perfil;

        Escenario(long semilla) {
            Random azar = new Random(semilla);
            List<String> urls = new ArrayList<>();
            List<float[]> vectores = new ArrayList<>();
            String[] categorias = {"Remera", "Buzo", "Pantalon"};
            String[] marcas = {"A", "B", "C", "D"};
            for (int i = 0; i < PRODUCTOS; i++) {
                boolean indumentaria = i % 7 != 0;
                boolean conSlot = indumentaria && i % 5 != 0;
                String imagen = "img" + i;
                if (conSlot) {
                    urls.add(imagen);
                    vectores.add(ImageEmbeddingIndexTestSupport.unitario(azar, DIM));
                }
                int scoreP = 10 * azar.nextInt(6);
                catalogo.add(Product.builder()
                        .sitio("S").nombre("Item " + i).precio(1000).url(String.format("u%04d", i)).imagenUrl(imagen)
                        .categoria(categorias[azar.nextInt(categorias.length)]).genero("hombre").talles(List.of())
                        .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                        .marca(marcas[azar.nextInt(marcas.length)])
                        .rubro(indumentaria ? "indumentaria" : "tecnologia").build());
            }
            indice = ImageEmbeddingIndexTestSupport.indice(urls.toArray(new String[0]), vectores.toArray(new float[0][]));
            List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
            String[] tipos = {"like", "ver", "dislike", "detalle"};
            for (int i = 1; i < 40; i += 3) {
                eventos.add(new RecomendacionEventoRegistrado(UUID.randomUUID(), catalogo.get(i).url(),
                        tipos[i % tipos.length], null, null, AHORA));
            }
            perfil = TasteProfile.construir(eventos, catalogo, AHORA, indice);
        }
    }

    private List<String> fuerzaBruta(Escenario e, int desde, int tamanio) {
        List<Integer> posiciones = new ArrayList<>();
        for (int i = 0; i < e.catalogo.size(); i++) posiciones.add(i);
        Comparator<Integer> orden = Comparator
                .comparingDouble((Integer i) -> -exacto(e, i))
                .thenComparingInt(i -> e.catalogo.get(i).ml().scoreP())
                .thenComparing(i -> e.catalogo.get(i).url())
                .thenComparingInt(i -> i);
        posiciones.sort(orden);
        List<String> urls = new ArrayList<>();
        for (int i = desde; i < Math.min(posiciones.size(), desde + tamanio); i++) {
            urls.add(e.catalogo.get(posiciones.get(i)).url());
        }
        return urls;
    }

    private double exacto(Escenario e, int posicion) {
        Product p = e.catalogo.get(posicion);
        return servicio.baseMlScore(p) * (1.0 + AMPLITUD * e.perfil.afinidad(p));
    }

    @Test
    @DisplayName("the fixture has an embedding centroid, so the pruned path runs")
    void fixtureUsesEmbeddings() {
        assertThat(new Escenario(1).perfil.usaEmbeddings()).isTrue();
    }

    @Test
    @DisplayName("the pruned ranking equals the brute-force exact ranking on every page, deep ones and ties included")
    void prunedEqualsBruteForce() {
        int[][] paginas = {{0, 24}, {24, 24}, {240, 24}, {0, 1}, {0, 900}, {700, 50}, {880, 24}, {899, 5}, {1200, 24}};
        for (long semilla = 1; semilla <= 4; semilla++) {
            Escenario e = new Escenario(semilla);
            for (int[] pagina : paginas) {
                var ranked = servicio.rankPagina(e.catalogo, OutfitService.FeedbackModel.empty(), e.perfil,
                        pagina[0], pagina[1], false);

                assertThat(ranked.productos().stream().map(Product::url).toList())
                        .as("semilla %d desde %d tamanio %d", semilla, pagina[0], pagina[1])
                        .isEqualTo(fuerzaBruta(e, pagina[0], pagina[1]));
                assertThat(ranked.total()).isEqualTo(PRODUCTOS);
            }
        }
    }

    @Test
    @DisplayName("an unreasonably large page size does not break the pruned path")
    void hugePageSize() {
        Escenario e = new Escenario(2);

        var ranked = servicio.rankPagina(e.catalogo, OutfitService.FeedbackModel.empty(), e.perfil, 0,
                Integer.MAX_VALUE - 1, false);

        assertThat(ranked.productos().stream().map(Product::url).toList()).isEqualTo(fuerzaBruta(e, 0, PRODUCTOS));
    }
}

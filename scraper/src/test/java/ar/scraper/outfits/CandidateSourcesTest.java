package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("CandidateSources")
class CandidateSourcesTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final int DIM = 32;
    private final RecommendationService servicio = new RecommendationService();
    private final CandidateSources fuentes = new CandidateSources(servicio);

    private static Product producto(int i, String categoria, String marca, int scoreP, String rubro) {
        return Product.builder()
                .sitio("S" + (i % 4)).nombre("Item " + i).precio(1000).url(String.format("https://t/%05d", i))
                .imagenUrl("img" + i).categoria(categoria).genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca(marca).rubro(rubro).build();
    }

    private static List<Product> catalogo(int n) {
        String[] categorias = {"Remera", "Buzo", "Pantalon", "Campera"};
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lista.add(producto(i, categorias[i % categorias.length], "M" + (i % 11), (i * 7) % 100, "indumentaria"));
        }
        return lista;
    }

    private static RecomendacionEventoRegistrado evento(Product p, String tipo) {
        return new RecomendacionEventoRegistrado(UUID.randomUUID(), p.url(), tipo, null, null, AHORA);
    }

    @Test
    @DisplayName("weights are renormalized over the sources that are present")
    void weightsRenormalize() {
        assertThat(CandidateSources.pesos(true, true))
                .containsExactly(0.6, 0.25, 0.15);
        double[] sinVisual = CandidateSources.pesos(true, false);
        assertThat(sinVisual[0]).isCloseTo(0.6 / 0.75, within(1e-12));
        assertThat(sinVisual[1]).isZero();
        assertThat(sinVisual[2]).isCloseTo(0.15 / 0.75, within(1e-12));
        assertThat(CandidateSources.pesos(false, false)).containsExactly(0.0, 0.0, 1.0);
        double[] sinPerfil = CandidateSources.pesos(false, true);
        assertThat(sinPerfil[0] + sinPerfil[1] + sinPerfil[2]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    @DisplayName("an empty profile yields only the trend source, scored 1 - rank/K")
    void coldStart() {
        List<Product> productos = catalogo(600);

        var pool = fuentes.generar(productos, OutfitService.FeedbackModel.empty(), TasteProfile.sinDatos(), true);

        assertThat(pool.candidatos()).hasSize(CandidateSources.K_TENDENCIA);
        assertThat(pool.total()).isEqualTo(600);
        assertThat(pool.candidatos().get(0).puntaje()).isEqualTo(1.0);
        var esperado = servicio.rankPagina(productos, OutfitService.FeedbackModel.empty(), TasteProfile.sinDatos(), 0,
                CandidateSources.K_TENDENCIA, true).productos();
        assertThat(pool.productos()).isEqualTo(esperado);
        assertThat(pool.candidatos().get(10).puntaje()).isCloseTo(1.0 - 10.0 / CandidateSources.K_TENDENCIA,
                within(1e-12));
    }

    @Test
    @DisplayName("profile and trend sources merge without duplicate urls and the profile source lifts its liked taste")
    void profileAndTrendMerge() {
        List<Product> productos = catalogo(1000);
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (int i = 0; i < 12; i++) eventos.add(evento(productos.get(i * 4 + 1), "like"));
        TasteProfile perfil = TasteProfile.construir(eventos, productos, AHORA);

        var pool = fuentes.generar(productos, OutfitService.FeedbackModel.empty(), perfil, true);

        Set<String> urls = new HashSet<>();
        for (Product p : pool.productos()) assertThat(urls.add(p.url())).isTrue();
        assertThat(pool.candidatos().size()).isBetween(CandidateSources.K_PERFIL,
                CandidateSources.K_PERFIL + CandidateSources.K_TENDENCIA);
        double[] pesos = CandidateSources.pesos(true, false);
        var mejorPerfil = servicio.rankPagina(productos, OutfitService.FeedbackModel.empty(), perfil, 0, 1, true)
                .productos().get(0);
        var candidato = pool.candidatos().stream().filter(c -> c.producto() == mejorPerfil).findFirst().orElseThrow();
        assertThat(candidato.puntaje()).isGreaterThanOrEqualTo(pesos[0] - 1e-12);
    }

    @Test
    @DisplayName("the visual source adds pure-centroid neighbours that neither other source returned")
    void visualNeighbours() {
        Random azar = new Random(11);
        int n = 1500;
        List<Product> productos = new ArrayList<>();
        List<String> imagenes = new ArrayList<>();
        List<float[]> vectores = new ArrayList<>();
        float[] base = ImageEmbeddingIndexTestSupport.unitario(azar, DIM);
        for (int i = 0; i < n; i++) {
            productos.add(producto(i, "Remera", "M" + (i % 5), 90, "indumentaria"));
            imagenes.add("img" + i);
            float[] v = ImageEmbeddingIndexTestSupport.unitario(azar, DIM);
            if (i >= 1300) for (int d = 0; d < DIM; d++) v[d] = v[d] * 0.2f + base[d];
            vectores.add(v);
        }
        var indice = ImageEmbeddingIndexTestSupport.indice(imagenes.toArray(new String[0]),
                vectores.toArray(new float[0][]));
        List<RecomendacionEventoRegistrado> eventos = List.of(evento(productos.get(1400), "like"),
                evento(productos.get(1450), "like"));
        TasteProfile perfil = TasteProfile.construir(eventos, productos, AHORA, indice);
        assertThat(perfil.usaEmbeddings()).isTrue();

        var pool = fuentes.generar(productos, OutfitService.FeedbackModel.empty(), perfil, true);

        Set<String> urls = new HashSet<>();
        for (Product p : pool.productos()) assertThat(urls.add(p.url())).isTrue();
        long cercanos = pool.productos().stream().filter(p -> Integer.parseInt(p.url().substring(10)) >= 1300).count();
        assertThat(cercanos).isGreaterThanOrEqualTo(180);
        assertThat(pool.candidatos().size()).isGreaterThan(CandidateSources.K_PERFIL);
    }

    @Test
    @DisplayName("ineligible, exact-url disliked and dismissed-category products never enter the pool")
    void exclusions() {
        List<Product> productos = new ArrayList<>(catalogo(400));
        productos.add(Product.builder().sitio("S").nombre("Kid").precio(1).url("https://t/kid").imagenUrl("i")
                .categoria("Remera").genero("infantil").talles(List.of())
                .ml(new Product.MlScore(0, List.of("all_time_low"), true, "sube", 0, 0.0, "standard"))
                .marca("K").rubro("indumentaria").build());
        String vetada = productos.get(0).url();
        var modelo = new OutfitService.FeedbackModel(Set.of(vetada), Map.of(), Set.of("Buzo"));

        var pool = fuentes.generar(productos, modelo, TasteProfile.sinDatos(), true);

        assertThat(pool.productos()).extracting(Product::url).doesNotContain(vetada, "https://t/kid");
        assertThat(pool.productos()).noneMatch(p -> "Buzo".equals(p.categoria()));
    }

    @Test
    @DisplayName("a null profile is treated as an empty one and a null-url product is never merged with another")
    void nullProfileAndBlankUrls() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Product base = producto(i, "Remera", "M", 10 * i, "indumentaria");
            productos.add(base.toBuilder().url(null).build());
        }

        var pool = fuentes.generar(productos, null, null, false);

        assertThat(pool.candidatos()).hasSize(5);
        assertThat(pool.total()).isEqualTo(5);
    }

    private CandidateSources.Pool referencia(List<Product> productos, OutfitService.FeedbackModel modelo,
                                             TasteProfile perfil, boolean agrupado) {
        boolean hayPerfil = !perfil.vacio();
        boolean hayVisual = perfil.usaEmbeddings();
        double[] pesos = CandidateSources.pesos(hayPerfil, hayVisual);
        Map<String, Double> puntajes = new java.util.LinkedHashMap<>();
        Map<String, Product> porClave = new java.util.HashMap<>();
        var tendencia = servicio.rankPagina(productos, modelo, TasteProfile.sinDatos(), 0,
                CandidateSources.K_TENDENCIA, agrupado);
        acumular(puntajes, porClave, tendencia.productos(), CandidateSources.K_TENDENCIA, pesos[2]);
        if (hayPerfil) {
            acumular(puntajes, porClave, servicio.rankPagina(productos, modelo, perfil, 0, CandidateSources.K_PERFIL,
                    agrupado).productos(), CandidateSources.K_PERFIL, pesos[0]);
        }
        if (hayVisual) {
            List<Product> vecinos = productos.stream()
                    .filter(p -> !Double.isNaN(perfil.similitudVisual(p)) && RecommendationService.admitido(p, modelo))
                    .sorted(java.util.Comparator.comparingDouble((Product p) -> -perfil.similitudVisual(p))
                            .thenComparing(CandidateSources::clave))
                    .limit(CandidateSources.K_VISUAL).toList();
            acumular(puntajes, porClave, vecinos, CandidateSources.K_VISUAL, pesos[1]);
        }
        List<CandidateSources.Candidato> lista = new ArrayList<>();
        puntajes.forEach((clave, puntaje) -> lista.add(new CandidateSources.Candidato(porClave.get(clave), puntaje)));
        lista.sort(java.util.Comparator.comparingDouble(CandidateSources.Candidato::puntaje).reversed()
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

    private void verificarEquivalencia(List<Product> productos, OutfitService.FeedbackModel modelo,
                                       TasteProfile perfil, boolean agrupado) {
        long semilla = 987654321L;
        var muestra = new ExplorationSample(semilla, 300 + CandidateSources.MAX_POOL);

        var fusionado = fuentes.generar(productos, modelo, perfil, agrupado, muestra);

        var esperado = referencia(productos, modelo, perfil, agrupado);
        assertThat(fusionado.total()).isEqualTo(esperado.total());
        assertThat(fusionado.candidatos()).hasSameSizeAs(esperado.candidatos());
        for (int i = 0; i < esperado.candidatos().size(); i++) {
            assertThat(fusionado.candidatos().get(i).producto()).isSameAs(esperado.candidatos().get(i).producto());
            assertThat(fusionado.candidatos().get(i).puntaje()).isEqualTo(esperado.candidatos().get(i).puntaje());
        }
        Set<String> enPool = new HashSet<>();
        for (Product p : esperado.productos()) enPool.add(CandidateSources.clave(p));
        List<Product> exploracion = productos.stream()
                .filter(p -> !perfil.tocado(p) && RecommendationService.admitido(p, modelo)
                        && !enPool.contains(CandidateSources.clave(p)))
                .sorted(java.util.Comparator
                        .comparingLong((Product p) -> ExplorationSample.prioridad(semilla, CandidateSources.clave(p)))
                        .thenComparing(CandidateSources::clave))
                .limit(300).toList();
        assertThat(fusionado.exploracion()).hasSize(exploracion.size());
        for (int i = 0; i < exploracion.size(); i++) {
            assertThat(fusionado.exploracion().get(i)).isSameAs(exploracion.get(i));
        }
    }

    @Test
    @DisplayName("the fused single pass equals the three separate sources without embeddings")
    void fusedEqualsSeparateWithoutEmbeddings() {
        for (long semilla = 1; semilla <= 4; semilla++) {
            Random azar = new Random(semilla);
            List<Product> productos = new ArrayList<>(catalogo(1800));
            productos.add(producto(9001, "Remera", "Z", 50, "indumentaria").toBuilder().genero("infantil").build());
            List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
            for (int i = 0; i < 25; i++) {
                eventos.add(evento(productos.get(azar.nextInt(900)), i % 5 == 0 ? "dislike" : "like"));
            }
            TasteProfile perfil = TasteProfile.construir(eventos, productos, AHORA);
            var modelo = new OutfitService.FeedbackModel(Set.of(productos.get(5).url()), Map.of(), Set.of("Campera"));
            verificarEquivalencia(productos, modelo, perfil, semilla % 2 == 0);
            verificarEquivalencia(productos, OutfitService.FeedbackModel.empty(), TasteProfile.sinDatos(), true);
        }
    }

    @Test
    @DisplayName("the fused single pass equals the three separate sources with embeddings")
    void fusedEqualsSeparateWithEmbeddings() {
        for (long semilla = 1; semilla <= 3; semilla++) {
            Random azar = new Random(semilla);
            List<Product> productos = new ArrayList<>();
            List<String> imagenes = new ArrayList<>();
            List<float[]> vectores = new ArrayList<>();
            String[] categorias = {"Remera", "Buzo", "Pantalon", "Campera"};
            for (int i = 0; i < 2000; i++) {
                boolean indumentaria = i % 6 != 0;
                productos.add(producto(i, categorias[azar.nextInt(4)], "M" + azar.nextInt(15), azar.nextInt(100),
                        indumentaria ? "indumentaria" : "tecnologia"));
                if (indumentaria && i % 4 != 0) {
                    imagenes.add("img" + i);
                    vectores.add(ImageEmbeddingIndexTestSupport.unitario(azar, DIM));
                }
            }
            var indice = ImageEmbeddingIndexTestSupport.indice(imagenes.toArray(new String[0]),
                    vectores.toArray(new float[0][]));
            List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
            for (int i = 1; i < 60; i += 3) eventos.add(evento(productos.get(i), i % 7 == 0 ? "dislike" : "like"));
            TasteProfile perfil = TasteProfile.construir(eventos, productos, AHORA, indice);
            assertThat(perfil.usaEmbeddings()).isTrue();
            var modelo = new OutfitService.FeedbackModel(Set.of(productos.get(8).url()), Map.of(), Set.of("Buzo"));

            verificarEquivalencia(productos, modelo, perfil, true);
            verificarEquivalencia(productos, OutfitService.FeedbackModel.empty(), perfil, false);
        }
    }
}

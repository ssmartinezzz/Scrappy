package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.outfits.TextSimilarityIndex;
import ar.scraper.outfits.TextSimilarityIndexProvider;
import ar.scraper.web.dto.EventosRecomendadosRequest;
import ar.scraper.web.support.SujetoDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RecomendadosController — per-user feed cache")
class RecomendadosCacheTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final String[] PALABRAS = {"algodon", "lino", "denim", "cuero", "lana", "seda", "nylon", "jean"};

    private final AtomicReference<Instant> instante = new AtomicReference<>(AHORA);
    private final Clock reloj = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instante.get();
        }
    };

    private ScraperService service;
    private FeedbackPort feedback;
    private FeedCache cache;
    private RecomendadosController conCache;
    private RecomendadosController sinCache;
    private List<Product> productos;
    private AggregatedResult resultado;
    private UUID usuario;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        feedback = mock(FeedbackPort.class);
        usuario = SujetoDePrueba.entrar("ADMIN");
        cache = new FeedCache(8);
        conCache = controlador(cache, TextSimilarityIndexProvider.vacio());
        sinCache = controlador(FeedCache.deshabilitada(), TextSimilarityIndexProvider.vacio());
        when(feedback.obtenerOutfitFeedback(any())).thenReturn(List.of());
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of());
        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt())).thenReturn(List.of());
        productos = catalogo(700);
        publicar(productos);
    }

    @AfterEach
    void limpiar() {
        SujetoDePrueba.salir();
    }

    private RecomendadosController controlador(FeedCache memoria, TextSimilarityIndexProvider textos) {
        return new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                new RecomendadosController.Dependencias(reloj, ImageEmbeddingIndexProvider.vacio(), textos, memoria));
    }

    private static List<Product> catalogo(int n) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int scoreP = (i * 37) % 100;
            lista.add(Product.builder().sitio("S" + (i / 15) % 6)
                    .nombre("Prenda " + PALABRAS[i % 8] + " " + PALABRAS[(i * 5 + 2) % 8] + " " + i).precio(1000)
                    .url(String.format("https://t/%05d", i)).imagenUrl("img" + i).categoria("C" + (i / 30) % 8)
                    .genero(i % 3 == 0 ? "mujer" : "hombre").talles(List.of())
                    .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                    .marca("M" + (i / 20) % 12).rubro("indumentaria").build());
        }
        return lista;
    }

    private void publicar(List<Product> lista) {
        resultado = new AggregatedResult(lista, Map.of(), Map.of(), null, 0, 0, Map.of());
        when(service.getLastResult()).thenReturn(resultado);
    }

    private static String pedir(RecomendadosController c, int pagina, String genero, String categoria) {
        var cuerpo = c.recomendados(pagina, 24, genero, categoria).getBody();
        return cuerpo.getData().toString() + cuerpo.getPage().getTotal() + "/" + cuerpo.getPage().getTotalPages();
    }

    private String pedir(int pagina) {
        return pedir(conCache, pagina, null, null);
    }

    private void evento(String tipo) {
        conCache.recomendadosEventos(new EventosRecomendadosRequest(List.of(
                new EventosRecomendadosRequest.Evento(productos.get(0).url(), tipo, null, null))));
    }

    private void leyoEventos(int veces) {
        verify(feedback, times(veces)).obtenerRecomendacionEventos(any(UUID.class), anyInt());
    }

    private void conLikeEn(int indice) {
        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt())).thenReturn(List.of(
                new RecomendacionEventoRegistrado(usuario, productos.get(indice).url(), "like", null, null, AHORA)));
    }

    @Test
    @DisplayName("the second identical request is served from the cache without reading the user's state")
    void hit() {
        String primera = pedir(0);
        String segunda = pedir(0);

        assertThat(segunda).isEqualTo(primera);
        leyoEventos(1);
    }

    @Test
    @DisplayName("any page inside the cached depth is a slice of the same entry and equals the uncached page")
    void pagesSliceTheCachedFeed() {
        conLikeEn(40);
        pedir(0);

        for (int pagina : new int[]{0, 1, 5, 9}) {
            assertThat(pedir(pagina)).isEqualTo(pedir(sinCache, pagina, null, null));
        }
        leyoEventos(1 + 4);
    }

    @Test
    @DisplayName("a page beyond the cached depth recomputes and still equals the uncached page")
    void deeperPageRecomputes() {
        conLikeEn(40);
        pedir(0);
        int lecturasAntes = 1;

        String honda = pedir(20);

        assertThat(honda).isEqualTo(pedir(sinCache, 20, null, null));
        leyoEventos(lecturasAntes + 1 + 1);
        pedir(21);
        leyoEventos(lecturasAntes + 1 + 1 + 1);
    }

    @Test
    @DisplayName("a cached response is byte-identical to an uncached one for the same state, with every kind of state")
    void cachedEqualsUncached() {
        when(feedback.obtenerOutfitFeedback(any())).thenReturn(List.of(
                new OutfitItemRow("catalog", productos.get(1).url(), false, "catalog"),
                new OutfitItemRow("catalog", productos.get(2).url(), true, "catalog")));
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of("C3"));
        conLikeEn(10);

        for (int vuelta = 0; vuelta < 2; vuelta++) {
            for (int pagina : new int[]{0, 3}) {
                assertThat(pedir(conCache, pagina, null, null)).isEqualTo(pedir(sinCache, pagina, null, null));
                assertThat(pedir(conCache, pagina, "mujer", null)).isEqualTo(pedir(sinCache, pagina, "mujer", null));
                assertThat(pedir(conCache, pagina, null, "C1")).isEqualTo(pedir(sinCache, pagina, null, "C1"));
                assertThat(pedir(conCache, pagina, "hombre", "C2")).isEqualTo(pedir(sinCache, pagina, "hombre", "C2"));
            }
        }
    }

    @Test
    @DisplayName("a text index that is ready serves the same feed as the uncached controller")
    void textSourceCachedEqualsUncached() {
        var indice = new TextSimilarityIndex(productos);
        var conTexto = controlador(new FeedCache(8), TextSimilarityIndexProvider.fijo(indice));
        var conTextoSinCache = controlador(FeedCache.deshabilitada(), TextSimilarityIndexProvider.fijo(indice));
        conLikeEn(10);

        assertThat(pedir(conTexto, 0, null, null)).isEqualTo(pedir(conTextoSinCache, 0, null, null));
        assertThat(pedir(conTexto, 0, null, null)).isEqualTo(pedir(conTextoSinCache, 0, null, null));
        assertThat(pedir(conTexto, 0, null, null)).isNotEqualTo(pedir(sinCache, 0, null, null));
    }

    @Test
    @DisplayName("an entry computed before the text index was ready is not served once it is")
    void textIndexReadinessIsPartOfTheKey() {
        conLikeEn(10);
        var compartida = new FeedCache(8);
        var antes = controlador(compartida, TextSimilarityIndexProvider.vacio());
        var despues = controlador(compartida, TextSimilarityIndexProvider.fijo(new TextSimilarityIndex(productos)));

        pedir(antes, 0, null, null);
        pedir(despues, 0, null, null);

        verify(feedback, times(2)).obtenerRecomendacionEventos(any(UUID.class), anyInt());
        assertThat(compartida.tamanio()).isEqualTo(2);
    }

    @Test
    @DisplayName("another user, another UTC day, another filter or another catalog never share an entry")
    void keyIsolation() {
        pedir(0);
        leyoEventos(1);

        SujetoDePrueba.entrar("ADMIN");
        pedir(0);
        leyoEventos(2);
        SujetoDePrueba.salir();
        when(service.getLastResult()).thenReturn(resultado);
        SujetoDePrueba.entrar("ADMIN");

        pedir(conCache, 0, "mujer", null);
        pedir(conCache, 0, null, "C1");
        leyoEventos(4);
    }

    @Test
    @DisplayName("the same user on the next UTC day recomputes")
    void nextDayRecomputes() {
        pedir(0);
        instante.set(AHORA.plus(Duration.ofHours(11)));
        pedir(0);
        leyoEventos(1);

        instante.set(AHORA.plus(Duration.ofHours(13)));
        pedir(0);

        leyoEventos(2);
    }

    @Test
    @DisplayName("a new catalog snapshot recomputes, and a blank or unisex filter shares the unfiltered entry")
    void catalogChangeAndFilterNormalization() {
        pedir(0);
        pedir(conCache, 0, "", "  ");
        pedir(conCache, 0, "UNISEX", null);
        leyoEventos(1);

        publicar(catalogo(700));
        pedir(0);

        leyoEventos(2);
    }

    @Test
    @DisplayName("filters differing only in case share an entry")
    void caseInsensitiveFilters() {
        pedir(conCache, 0, "Mujer", "c1");
        pedir(conCache, 0, "mujer", "C1");

        leyoEventos(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"like", "dislike", "favorito", "ver"})
    @DisplayName("signal events drop the user's cached feed")
    void signalEventsInvalidate(String tipo) {
        pedir(0);
        leyoEventos(1);

        evento(tipo);
        pedir(0);

        leyoEventos(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"impresion", "detalle"})
    @DisplayName("impressions and detail opens do not")
    void passiveEventsDoNotInvalidate(String tipo) {
        pedir(0);

        evento(tipo);
        pedir(0);

        leyoEventos(1);
    }

    @Test
    @DisplayName("a batch with one signal event invalidates")
    void mixedBatchInvalidates() {
        pedir(0);

        conCache.recomendadosEventos(new EventosRecomendadosRequest(List.of(
                new EventosRecomendadosRequest.Evento(productos.get(0).url(), "impresion", 100, 0),
                new EventosRecomendadosRequest.Evento(productos.get(1).url(), "like", null, null))));
        pedir(0);

        leyoEventos(2);
    }

    @Test
    @DisplayName("a like is reflected on the very next request")
    void likeReflectedImmediately() {
        String antes = pedir(0);

        conLikeEn(40);
        evento("like");
        String despues = pedir(0);

        assertThat(despues).isNotEqualTo(antes).isEqualTo(pedir(sinCache, 0, null, null));
    }

    @Test
    @DisplayName("feedback, dismiss and undismiss drop the user's cached feed")
    void otherWritesInvalidate() {
        pedir(0);
        conCache.recomendadosFeedback(Map.of("genero", "hombre",
                "items", List.of(Map.of("url", productos.get(3).url(), "liked", true))));
        pedir(0);
        leyoEventos(2);

        conCache.dismissCategoria(Map.of("categoria", "C1"));
        pedir(0);
        leyoEventos(3);

        conCache.undismissCategoria("C1");
        pedir(0);
        leyoEventos(4);
    }

    @Test
    @DisplayName("invalidating one user keeps another user's cached feed")
    void invalidationIsPerUser() {
        pedir(0);
        UUID otro = SujetoDePrueba.entrar("ADMIN");
        pedir(0);
        leyoEventos(2);

        evento("like");
        SujetoDePrueba.salir();
        SujetoDePrueba.entrar("ADMIN");
        assertThat(otro).isNotEqualTo(usuario);

        assertThat(cache.tamanio()).isEqualTo(1);
    }

    @Test
    @DisplayName("the cache is bounded: distinct filters never grow it past its capacity")
    void lruBound() {
        var acotada = new FeedCache(3);
        var controlador = controlador(acotada, TextSimilarityIndexProvider.vacio());

        for (int c = 0; c < 8; c++) pedir(controlador, 0, null, "C" + c);

        assertThat(acotada.tamanio()).isEqualTo(3);
    }

    private static final class ColaDeFondo implements java.util.concurrent.Executor {
        private final java.util.ArrayDeque<Runnable> tareas = new java.util.ArrayDeque<>();

        @Override
        public void execute(Runnable tarea) {
            tareas.add(tarea);
        }

        int tamanio() {
            return tareas.size();
        }

        void correr() {
            while (!tareas.isEmpty()) tareas.poll().run();
        }
    }

    private RecomendadosController conPrecalculo(ColaDeFondo cola) {
        return new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                new RecomendadosController.Dependencias(reloj, ImageEmbeddingIndexProvider.vacio(),
                        TextSimilarityIndexProvider.vacio(), new FeedCache(8),
                        new ar.scraper.outfits.BaseTendenciaProvider(cola)));
    }

    @Test
    @DisplayName("the prewarmed base gives the same feed as the inline one, before and after it is ready, for a user with exclusions")
    void prewarmedBaseIsTransparent() {
        when(feedback.obtenerOutfitFeedback(any())).thenReturn(List.of(
                new OutfitItemRow("catalog", productos.get(1).url(), false, "catalog")));
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of("C2"));
        conLikeEn(10);
        var cola = new ColaDeFondo();
        var precalentado = conPrecalculo(cola);
        String esperado = pedir(sinCache, 0, null, null);

        assertThat(pedir(precalentado, 0, null, null)).isEqualTo(esperado);
        cola.correr();
        SujetoDePrueba.entrar("ADMIN");
        assertThat(pedir(precalentado, 0, null, null)).isEqualTo(pedir(sinCache, 0, null, null));
    }

    @Test
    @DisplayName("a new catalog snapshot schedules a new prewarm and its feed is still correct")
    void newCatalogRebuildsThePrewarm() {
        var cola = new ColaDeFondo();
        var precalentado = conPrecalculo(cola);
        pedir(precalentado, 0, null, null);
        cola.correr();

        publicar(catalogo(650));

        assertThat(pedir(precalentado, 0, null, null)).isEqualTo(pedir(sinCache, 0, null, null));
        cola.correr();
        SujetoDePrueba.entrar("ADMIN");
        assertThat(pedir(precalentado, 0, null, null)).isEqualTo(pedir(sinCache, 0, null, null));
    }

    @Test
    @DisplayName("a catalog update event schedules both background builds with no request, and the first request uses them")
    void catalogEventPrewarmsBoth() {
        var colaTexto = new ColaDeFondo();
        var colaBase = new ColaDeFondo();
        var base = new ar.scraper.outfits.BaseTendenciaProvider(colaBase);
        var controlador = new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                new RecomendadosController.Dependencias(reloj, ImageEmbeddingIndexProvider.vacio(),
                        new TextSimilarityIndexProvider(colaTexto), new FeedCache(8), base));

        controlador.alActualizarseElCatalogo(new ar.scraper.catalog.CatalogoActualizado(1));

        assertThat(colaTexto.tamanio()).isEqualTo(1);
        assertThat(colaBase.tamanio()).isEqualTo(1);
        colaTexto.correr();
        colaBase.correr();
        assertThat(base.precalentada(productos, p -> {
            throw new IllegalStateException("no debe recalcular");
        })).isNotNull();
        conLikeEn(10);
        assertThat(pedir(controlador, 0, null, null)).isEqualTo(pedir(controlador(FeedCache.deshabilitada(),
                TextSimilarityIndexProvider.fijo(new TextSimilarityIndex(productos))), 0, null, null));
    }

    @Test
    @DisplayName("a catalog update event with no catalog does nothing")
    void catalogEventWithoutCatalog() {
        when(service.getLastResult()).thenReturn(null);
        var colaBase = new ColaDeFondo();
        var controlador = new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                new RecomendadosController.Dependencias(reloj, ImageEmbeddingIndexProvider.vacio(),
                        TextSimilarityIndexProvider.vacio(), new FeedCache(8),
                        new ar.scraper.outfits.BaseTendenciaProvider(colaBase)));

        controlador.alActualizarseElCatalogo(new ar.scraper.catalog.CatalogoActualizado(1));

        assertThat(colaBase.tamanio()).isZero();
    }

    @Test
    @DisplayName("without a catalog the response is empty and nothing is cached")
    void noCatalog() {
        when(service.getLastResult()).thenReturn(null);

        assertThat(conCache.recomendados(0, 24, null, null).getBody().getData()).isEmpty();
        assertThat(cache.tamanio()).isZero();
    }
}

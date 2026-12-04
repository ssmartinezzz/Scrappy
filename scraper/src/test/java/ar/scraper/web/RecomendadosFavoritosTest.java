package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.catalog.ProductPort;
import ar.scraper.favoritos.FavoritosPort;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.model.Product;
import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.outfits.TextSimilarityIndexProvider;
import ar.scraper.web.support.SujetoDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Recomendados and Favoritos — favorites in the feed")
class RecomendadosFavoritosTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");

    private ScraperService service;
    private FeedbackPort feedback;
    private FavoritosPort favoritosPort;
    private FeedCache cache;
    private List<Product> productos;
    private UUID usuario;

    @BeforeEach
    void setUp() {
        service = mock(ScraperService.class);
        feedback = mock(FeedbackPort.class);
        favoritosPort = mock(FavoritosPort.class);
        usuario = SujetoDePrueba.entrar("ADMIN");
        cache = new FeedCache(8);
        when(feedback.obtenerOutfitFeedback(any())).thenReturn(List.of());
        when(feedback.obtenerCategoriaDismiss(any())).thenReturn(Set.of());
        when(feedback.obtenerRecomendacionEventos(any(UUID.class), anyInt())).thenReturn(List.of());
        when(favoritosPort.listarFavoritos(any())).thenReturn(List.of());
        productos = catalogo();
        when(service.getLastResult())
                .thenReturn(new AggregatedResult(productos, Map.of(), Map.of(), null, 0, 0, Map.of()));
    }

    @AfterEach
    void limpiar() {
        SujetoDePrueba.salir();
    }

    private static List<Product> catalogo() {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            int scoreP = 40 + (i * 37) % 60;
            lista.add(Product.builder().sitio("S" + (i / 15) % 6).nombre("Prenda " + i).precio(1000)
                    .url(String.format("https://ropa/%05d", i)).imagenUrl("img" + i).categoria("C" + (i / 30) % 8)
                    .genero("hombre").talles(List.of())
                    .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                    .marca("M" + (i / 20) % 12).rubro("indumentaria").build());
        }
        for (int i = 0; i < 20; i++) {
            lista.add(Product.builder().sitio("T" + i % 5).nombre("Disco NVMe " + i).precio(1000)
                    .url(String.format("https://nvme/%05d", i)).imagenUrl("nv" + i).categoria("Almacenamiento")
                    .talles(List.of())
                    .ml(new Product.MlScore(30, List.of(), false, "estable", 30, 0.0, "standard"))
                    .marca("N" + i % 7).rubro("tecnologia").build());
        }
        return lista;
    }

    private RecomendadosController controlador(FavoritosPort favoritos) {
        return new RecomendadosController(service, feedback, new RecommendationService(),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(),
                new RecomendadosController.Dependencias(Clock.fixed(AHORA, ZoneOffset.UTC),
                        ImageEmbeddingIndexProvider.vacio(), TextSimilarityIndexProvider.vacio(),
                        FeedCache.deshabilitada()),
                favoritos);
    }

    private static Map<String, String> favorito(String url, String agregado) {
        Map<String, String> fila = new HashMap<>();
        fila.put("url", url);
        fila.put("added_at", agregado);
        return fila;
    }

    private List<String> urls(RecomendadosController c) {
        var cuerpo = c.recomendados(0, 24, null, null).getBody();
        List<String> urls = new ArrayList<>();
        cuerpo.getData().forEach(n -> urls.add(n.get("url").asText()));
        return urls;
    }

    @Test
    @DisplayName("a favorited URL never appears in the feed, even when it ranks first")
    void favoritedUrlIsNeverRecommended() {
        List<String> sinFavoritos = urls(controlador(null));
        String favorita = sinFavoritos.stream().filter(u -> u.startsWith("https://nvme/"))
                .findFirst().orElseThrow();

        when(favoritosPort.listarFavoritos(usuario))
                .thenReturn(List.of(favorito(favorita, "2026-12-01T10:00:00Z")));
        assertThat(urls(controlador(favoritosPort))).doesNotContain(favorita);
    }

    @Test
    @DisplayName("favorites with a null or malformed added_at still build the profile and are excluded")
    void unparseableTimestampIsTolerated() {
        when(favoritosPort.listarFavoritos(usuario)).thenReturn(List.of(
                favorito("https://nvme/00001", null), favorito("https://nvme/00002", "ayer"),
                favorito("", "2026-12-01T10:00:00Z")));
        assertThat(urls(controlador(favoritosPort))).doesNotContain("https://nvme/00001", "https://nvme/00002");
    }

    @Test
    @DisplayName("a controller without a favorites source behaves as before")
    void noSourceMeansNoFavorites() {
        assertThat(urls(controlador(null))).hasSize(24);
    }

    @Test
    @DisplayName("adding and removing a favorite invalidates the user's cached feed")
    void favoriteChangesInvalidateTheCache() {
        var controlador = new FavoritosController(favoritosPort, mock(ProductPort.class),
                new ar.scraper.security.ActorResolver(), PoliticaStock.porDefecto(), cache);
        var clave = new FeedCache.Clave(usuario, 1L, 1, 1, "", "");
        var entrada = new FeedCache.Entrada(new ar.scraper.outfits.FeedReranker.Ranking(List.of(), 0), 0, 0);
        Object catalogo = new Object();

        cache.guardar(clave, catalogo, entrada, cache.marca());
        assertThat(cache.buscar(clave, catalogo)).isNotNull();
        controlador.addFavorito(Map.of("url", "https://nvme/00001", "sitio", "T"));
        assertThat(cache.buscar(clave, catalogo)).isNull();

        cache.guardar(clave, catalogo, entrada, cache.marca());
        assertThat(cache.buscar(clave, catalogo)).isNotNull();
        controlador.deleteFavorito("https://nvme/00001");
        assertThat(cache.buscar(clave, catalogo)).isNull();
    }

    @Test
    @DisplayName("the legacy constructors of FavoritosController keep working without a cache")
    void legacyConstructorsAreNoOp() {
        var controlador = new FavoritosController(favoritosPort, mock(ProductPort.class),
                new ar.scraper.security.ActorResolver());
        assertThat(controlador.addFavorito(Map.of("url", "u", "sitio", "s")).getStatusCode().value()).isEqualTo(200);
        assertThat(controlador.deleteFavorito("u").getStatusCode().value()).isEqualTo(200);
    }
}

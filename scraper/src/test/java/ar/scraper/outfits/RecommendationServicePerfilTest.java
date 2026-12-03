package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RecommendationService — taste profile ranking")
class RecommendationServicePerfilTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private final RecommendationService servicio = new RecommendationService();

    private static Product producto(String url, String categoria, String marca, int scoreP) {
        return Product.builder()
                .sitio("TestSitio").nombre("Item " + url).precio(1000).url(url).imagenUrl("img")
                .categoria(categoria).genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca(marca).rubro("indumentaria").build();
    }

    private static RecomendacionEventoRegistrado ev(String url, String tipo) {
        return new RecomendacionEventoRegistrado(UUID.randomUUID(), url, tipo, null, null, AHORA);
    }

    private static List<String> urls(RecommendationService.PaginaRankeada pagina) {
        return pagina.productos().stream().map(Product::url).toList();
    }

    @Test
    @DisplayName("an empty profile ranks by the base score alone")
    void emptyProfileRanksByBase() {
        List<Product> catalogo = List.of(producto("caro", "Buzo", "A", 90), producto("barato", "Remera", "B", 10));

        var pagina = servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(),
                TasteProfile.sinDatos(), 0, 10, false);

        assertThat(urls(pagina)).containsExactly("barato", "caro");
    }

    @Test
    @DisplayName("a liked category lifts a product above a cheaper one")
    void profileReorders() {
        Product favorito = producto("liked", "Buzo", "A", 40);
        Product otro = producto("otro", "Remera", "B", 30);
        List<Product> catalogo = List.of(favorito, otro, producto("cat", "Buzo", "A", 41));
        var perfil = TasteProfile.construir(List.of(ev("liked", "like")), catalogo, AHORA);

        var sin = servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(), TasteProfile.sinDatos(),
                0, 10, false);
        var con = servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(), perfil, 0, 10, false);

        assertThat(urls(sin).get(0)).isEqualTo("otro");
        assertThat(urls(con).get(0)).isNotEqualTo("otro");
    }

    @Test
    @DisplayName("a disliked profile pushes the bucket down without removing it")
    void dislikeLowersButDoesNotVeto() {
        Product vetado = producto("vetado", "Buzo", "A", 40);
        Product hermano = producto("hermano", "Buzo", "A", 41);
        Product otro = producto("otro", "Remera", "B", 42);
        List<Product> catalogo = List.of(vetado, hermano, otro);
        var perfil = TasteProfile.construir(List.of(ev("vetado", "dislike")), catalogo, AHORA);

        var pagina = servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(), perfil, 0, 10, false);

        assertThat(urls(pagina)).containsExactlyInAnyOrder("vetado", "hermano", "otro");
        assertThat(urls(pagina).get(0)).isEqualTo("otro");
    }

    @Test
    @DisplayName("with a profile the exclusion set holds exact urls and the category dismiss still applies")
    void exclusionIsByExactUrl() {
        Product vetado = producto("vetado", "Buzo", "A", 40);
        Product hermano = producto("hermano", "Buzo", "A", 41);
        Product descartada = producto("descartada", "Zapatilla", "C", 40);
        var modelo = new OutfitService.FeedbackModel(Set.of("vetado"), Map.of(), Set.of("Zapatilla"));

        var pagina = servicio.rankPagina(List.of(vetado, hermano, descartada), modelo,
                TasteProfile.sinDatos(), 0, 10, false);

        assertThat(urls(pagina)).containsExactly("hermano");
        assertThat(pagina.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("the profile replaces the like-count boost")
    void profileReplacesLikeBoost() {
        Product a = producto("a", "Buzo", "A", 50);
        Product b = producto("b", "Remera", "B", 60);
        var conLikes = new OutfitService.FeedbackModel(Set.of(), Map.of("B|Remera", 5), Set.of());

        var legado = servicio.rankPagina(List.of(a, b), conLikes, 0, 10, false);
        var perfil = servicio.rankPagina(List.of(a, b), conLikes, TasteProfile.sinDatos(), 0, 10, false);

        assertThat(urls(legado)).containsExactly("b", "a");
        assertThat(urls(perfil)).containsExactly("a", "b");
    }

    @Test
    @DisplayName("a null profile behaves like an empty one with exact-url exclusion")
    void nullProfile() {
        Product a = producto("a", "Buzo", "A", 50);
        var modelo = new OutfitService.FeedbackModel(Set.of("a"), Map.of(), Set.of());

        assertThat(servicio.rankPagina(List.of(a), modelo, null, 0, 10, false).total()).isZero();
    }
}

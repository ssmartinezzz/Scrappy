package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeedReranker")
class FeedRerankerTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final int PAGINA = 24;
    private final RecommendationService servicio = new RecommendationService();
    private final FeedReranker reranker = new FeedReranker(servicio);

    private static Product producto(int i, String categoria, String marca, String sitio, int scoreP) {
        return Product.builder()
                .sitio(sitio).nombre("Item " + i).precio(1000).url(String.format("https://t/%05d", i))
                .imagenUrl("img" + i).categoria(categoria).genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca(marca).rubro("indumentaria").build();
    }

    private static List<Product> catalogoEnBloques(int n) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lista.add(producto(i, "C" + (i / 30) % 8, "M" + (i / 20) % 12, "S" + (i / 15) % 6, (i * 100) / n));
        }
        return lista;
    }

    private static List<Product> catalogoVariado(int n) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lista.add(producto(i, "C" + (i * 7 % 13), "M" + (i * 5 % 29), "S" + (i * 3 % 8), (i * 37) % 100));
        }
        return lista;
    }

    private static TasteProfile perfilQueLeGusta(List<Product> productos, String categoria) {
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (Product p : productos) {
            if (categoria.equals(p.categoria()) && eventos.size() < 6) {
                eventos.add(new RecomendacionEventoRegistrado(USUARIO, p.url(), "like", null, null, AHORA));
            }
        }
        return TasteProfile.construir(eventos, productos, AHORA);
    }

    private FeedReranker.Solicitud solicitud(List<Product> productos, TasteProfile perfil, UUID sujeto, Instant ahora,
                                             boolean topeCategoria) {
        return new FeedReranker.Solicitud(productos, productos, OutfitService.FeedbackModel.empty(), perfil, sujeto,
                ahora, topeCategoria, true);
    }

    private List<Product> feed(FeedReranker.Solicitud s, int cantidad) {
        return reranker.pagina(s, 0, cantidad).productos();
    }

    private static void verificarVentanas(List<Product> lista, boolean topeCategoria) {
        for (int inicio = 0; inicio + PAGINA <= lista.size(); inicio += PAGINA) {
            Map<String, Integer> categorias = new HashMap<>();
            Map<String, Integer> marcas = new HashMap<>();
            Map<String, Integer> sitios = new HashMap<>();
            for (Product p : lista.subList(inicio, inicio + PAGINA)) {
                categorias.merge(p.categoria(), 1, Integer::sum);
                marcas.merge(p.marca(), 1, Integer::sum);
                sitios.merge(p.sitio(), 1, Integer::sum);
            }
            if (topeCategoria) assertThat(categorias.values()).as("categoria ventana %d", inicio).allMatch(c -> c <= 4);
            assertThat(marcas.values()).as("marca ventana %d", inicio).allMatch(c -> c <= 3);
            assertThat(sitios.values()).as("sitio ventana %d", inicio).allMatch(c -> c <= 6);
        }
    }

    @Test
    @DisplayName("every 24-item window respects the category, brand and site caps")
    void capsPerWindow() {
        List<Product> productos = catalogoEnBloques(1200);

        List<Product> lista = feed(solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, true), 240);

        assertThat(lista).hasSize(240);
        verificarVentanas(lista, true);
    }

    @Test
    @DisplayName("a violator is deferred, never dropped: the whole catalog comes out exactly once")
    void deferralNeverDrops() {
        List<Product> productos = catalogoEnBloques(300);

        List<Product> lista = feed(solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, true), 1000);

        assertThat(lista).hasSameSizeAs(productos);
        assertThat(lista.stream().map(Product::url).toList()).doesNotHaveDuplicates();
        assertThat(new HashSet<>(lista)).isEqualTo(new HashSet<>(productos));
    }

    @Test
    @DisplayName("when no candidate satisfies the caps the head is relaxed instead of starving the feed")
    void relaxesWhenNothingFits() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 60; i++) productos.add(producto(i, "Unica", "Unica", "Unico", i));

        List<Product> lista = feed(solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, true), 60);

        assertThat(lista).hasSize(60);
    }

    @Test
    @DisplayName("one slot in eight is exploration: outside the candidate pool and never a touched category")
    void explorationRatio() {
        List<Product> productos = catalogoVariado(3000);
        TasteProfile perfil = perfilQueLeGusta(productos, "C3");
        var s = solicitud(productos, perfil, USUARIO, AHORA, true);
        Set<String> pool = new HashSet<>();
        new CandidateSources(servicio).generar(productos, s.modelo(), perfil, true).productos()
                .forEach(p -> pool.add(p.url()));

        List<Product> lista = feed(s, PAGINA * 5);

        int exploradas = 0;
        for (int i = 0; i < lista.size(); i++) {
            if (i % FeedReranker.CADA_RESERVA == FeedReranker.CADA_RESERVA / 2 - 1) continue;
            boolean fueraDelPool = !pool.contains(lista.get(i).url());
            assertThat(fueraDelPool).as("posicion %d", i).isEqualTo(i % FeedReranker.CADA_EXPLORACION == 7);
            if (fueraDelPool) {
                exploradas++;
                assertThat(lista.get(i).categoria()).isNotEqualTo("C3");
            }
        }
        assertThat(exploradas).isEqualTo(lista.size() / FeedReranker.CADA_EXPLORACION);
    }

    @Test
    @DisplayName("any page is a slice of the same list: pages concatenate to it and no url repeats over 10 pages")
    void pagesAreSlices() {
        List<Product> productos = catalogoVariado(3000);
        TasteProfile perfil = perfilQueLeGusta(productos, "C5");
        var s = solicitud(productos, perfil, USUARIO, AHORA, true);

        List<Product> completa = feed(s, PAGINA * 10);
        List<Product> pegadas = new ArrayList<>();
        for (int pagina = 0; pagina < 10; pagina++) {
            pegadas.addAll(reranker.pagina(s, pagina * PAGINA, PAGINA).productos());
        }

        assertThat(pegadas).containsExactlyElementsOf(completa);
        assertThat(pegadas.stream().map(Product::url).toList()).doesNotHaveDuplicates().hasSize(240);
        assertThat(feed(s, PAGINA * 10)).containsExactlyElementsOf(completa);
    }

    @Test
    @DisplayName("pages past the candidate pool continue the ranking without repeating anything")
    void deepPagesPastThePool() {
        List<Product> productos = catalogoVariado(4000);
        TasteProfile perfil = perfilQueLeGusta(productos, "C2");
        var s = solicitud(productos, perfil, USUARIO, AHORA, true);

        List<Product> pegadas = new ArrayList<>();
        for (int pagina = 0; pagina < 60; pagina++) {
            pegadas.addAll(reranker.pagina(s, pagina * PAGINA, PAGINA).productos());
        }

        assertThat(pegadas).hasSize(60 * PAGINA);
        assertThat(pegadas.stream().map(Product::url).toList()).doesNotHaveDuplicates();
        assertThat(pegadas).containsExactlyElementsOf(feed(s, 60 * PAGINA));
    }

    @Test
    @DisplayName("the seed depends on the user, the UTC day and the catalog; the same inputs give the same list")
    void seedInputs() {
        List<Product> productos = catalogoVariado(3000);
        TasteProfile perfil = perfilQueLeGusta(productos, "C1");

        List<Product> base = feed(solicitud(productos, perfil, USUARIO, AHORA, true), PAGINA);
        List<Product> mismoDia = feed(solicitud(productos, perfil, USUARIO, AHORA.plusSeconds(3600), true), PAGINA);
        List<Product> otroDia = feed(solicitud(productos, perfil, USUARIO, AHORA.plusSeconds(86_400), true), PAGINA);
        List<Product> otroUsuario = feed(solicitud(productos, perfil, UUID.randomUUID(), AHORA, true), PAGINA);

        assertThat(mismoDia).containsExactlyElementsOf(base);
        assertThat(otroDia).isNotEqualTo(base);
        assertThat(otroUsuario).isNotEqualTo(base);
    }

    @Test
    @DisplayName("a null user and an empty profile still produce a deterministic, duplicate-free feed")
    void coldStartAnonymous() {
        List<Product> productos = catalogoVariado(1500);
        var s = solicitud(productos, null, null, AHORA, true);

        List<Product> a = feed(s, PAGINA * 4);
        List<Product> b = feed(s, PAGINA * 4);

        assertThat(a).hasSize(PAGINA * 4).containsExactlyElementsOf(b);
        assertThat(a.stream().map(Product::url).toList()).doesNotHaveDuplicates();
        verificarVentanas(a, true);
    }

    @Test
    @DisplayName("a category filter disables the category cap but keeps the brand and site caps")
    void filterDisablesCategoryCap() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            productos.add(producto(i, i < 150 ? "A" : "B" + (i % 8), "M" + i, "S" + (i % 6), i < 150 ? 10 : 80));
        }

        List<Product> conTope = feed(solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, true), PAGINA);
        List<Product> sinTope = feed(solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, false), PAGINA);

        assertThat(conTope.stream().filter(p -> "A".equals(p.categoria())).count()).isLessThanOrEqualTo(4);
        assertThat(sinTope.stream().filter(p -> "A".equals(p.categoria())).count()).isGreaterThanOrEqualTo(20);
        verificarVentanas(sinTope, false);
    }

    @Test
    @DisplayName("total keeps meaning eligible count and excluded urls and categories never appear, not even as exploration")
    void totalAndExclusions() {
        List<Product> productos = new ArrayList<>(catalogoVariado(800));
        productos.add(producto(9000, "C1", "K", "S0", 0).toBuilder().genero("infantil").build());
        String vetada = productos.get(3).url();
        var modelo = new OutfitService.FeedbackModel(Set.of(vetada), Map.of(), Set.of("C4"));
        var s = new FeedReranker.Solicitud(productos, productos, modelo, TasteProfile.sinDatos(), USUARIO, AHORA,
                true, true);

        var pagina = reranker.pagina(s, 0, 800);

        long elegibles = productos.stream().filter(p -> !"infantil".equals(p.genero()) && !p.url().equals(vetada)
                && !"C4".equals(p.categoria())).count();
        assertThat(pagina.total()).isEqualTo((int) elegibles);
        assertThat(pagina.productos()).hasSize((int) elegibles);
        assertThat(pagina.productos()).extracting(Product::url).doesNotContain(vetada, productos.get(800).url());
        assertThat(pagina.productos()).noneMatch(p -> "C4".equals(p.categoria()));
    }

    @Test
    @DisplayName("a page past the end is empty and a null catalog is an empty page")
    void edges() {
        List<Product> productos = catalogoVariado(50);
        var s = solicitud(productos, TasteProfile.sinDatos(), USUARIO, AHORA, true);

        assertThat(reranker.pagina(s, 100, PAGINA).productos()).isEmpty();
        assertThat(reranker.pagina(solicitud(null, null, USUARIO, AHORA, true), 0, PAGINA).total()).isZero();
    }
}

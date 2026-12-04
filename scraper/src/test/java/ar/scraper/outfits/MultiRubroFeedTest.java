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

@DisplayName("Feed multi-rubro: favorites, juguetes eligibility and per-rubro reservation")
class MultiRubroFeedTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private final RecommendationService servicio = new RecommendationService();
    private final FeedReranker reranker = new FeedReranker(servicio);

    private static Product ropa(int i, int scoreP) {
        return Product.builder().sitio("S" + (i / 15) % 6).nombre("Prenda " + i).precio(1000)
                .url(String.format("https://ropa/%05d", i)).imagenUrl("img" + i).categoria("C" + (i / 30) % 8)
                .genero("hombre").talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca("M" + (i / 20) % 12).rubro("indumentaria").build();
    }

    private static Product nvme(int i, int scoreP) {
        return Product.builder().sitio("T" + i % 5).nombre("Disco NVMe " + i).precio(1000)
                .url(String.format("https://nvme/%05d", i)).imagenUrl("nv" + i).categoria("Almacenamiento")
                .talles(List.of())
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .marca("N" + i % 7).rubro("tecnologia").build();
    }

    private static Product lego(String genero, String deporte) {
        return Product.builder().sitio("J").nombre("LEGO set").precio(1000).url("https://lego/1")
                .categoria("Juguete").genero(genero).deporte(deporte).talles(List.of()).rubro("juguetes").build();
    }

    private static List<Product> catalogo() {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < 600; i++) lista.add(ropa(i, 20 + (i * 37) % 50));
        for (int i = 0; i < 40; i++) lista.add(nvme(i, 85 + (i * 13) % 15));
        return lista;
    }

    private static List<RecomendacionEventoRegistrado> likes(List<Product> productos, String prefijo, int cuantos) {
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>();
        for (Product p : productos) {
            if (p.url().startsWith(prefijo) && eventos.size() < cuantos) {
                eventos.add(new RecomendacionEventoRegistrado(USUARIO, p.url(), "like", null, null, AHORA));
            }
        }
        return eventos;
    }

    private static List<TasteProfile.Favorito> favoritos(List<Product> productos, String prefijo, int cuantos) {
        List<TasteProfile.Favorito> lista = new ArrayList<>();
        for (Product p : productos) {
            if (p.url().startsWith(prefijo) && lista.size() < cuantos) {
                lista.add(new TasteProfile.Favorito(p.url(), AHORA.minusSeconds(3600)));
            }
        }
        return lista;
    }

    private List<Product> feed(List<Product> productos, TasteProfile perfil, OutfitService.FeedbackModel modelo,
                               int cantidad) {
        var s = new FeedReranker.Solicitud(productos, productos, modelo, perfil, USUARIO, AHORA, true, true);
        return reranker.pagina(s, 0, cantidad).productos();
    }

    private static long almacenamiento(List<Product> lista) {
        return lista.stream().filter(p -> "Almacenamiento".equals(p.categoria())).count();
    }

    @Test
    @DisplayName("a juguetes item with genero=infantil is eligible in the feed and still vetoed for outfits")
    void juguetesEligibleInFeedOnly() {
        assertThat(EligibilityPolicy.elegibleEnFeed(lego("infantil", ""))).isTrue();
        assertThat(EligibilityPolicy.elegible(lego("infantil", ""))).isFalse();
        assertThat(EligibilityPolicy.elegibleEnFeed(lego("infantil", "futbol"))).isFalse();
        Product ropaInfantil = Product.builder().sitio("S").nombre("Remera").url("https://r/1").genero("infantil")
                .rubro("indumentaria").talles(List.of()).build();
        assertThat(EligibilityPolicy.elegibleEnFeed(ropaInfantil)).isFalse();
        assertThat(EligibilityPolicy.elegibleEnFeed(null)).isFalse();
        assertThat(RecommendationService.admitido(lego("infantil", ""), OutfitService.FeedbackModel.empty()))
                .isTrue();
    }

    @Test
    @DisplayName("favorites alone make a non-empty profile and feed the text weights, without an events list")
    void favoritesAloneBuildAProfile() {
        List<Product> productos = catalogo();
        var perfil = TasteProfile.construir(List.of(), favoritos(productos, "https://nvme/", 4), productos, AHORA,
                ImageEmbeddingIndex.sinDatos());
        assertThat(perfil.vacio()).isFalse();
        assertThat(perfil.hayMasaTextual()).isTrue();
        assertThat(perfil.pesosTexto()).containsOnlyKeys(favoritos(productos, "https://nvme/", 4).stream()
                .map(TasteProfile.Favorito::url).toArray(String[]::new));
        assertThat(perfil.tocado(nvme(99, 50))).isTrue();
        assertThat(perfil.rubrosAfines(4)).extracting(TasteProfile.RubroAfin::rubro).containsExactly("tecnologia");
    }

    @Test
    @DisplayName("a favorite with no timestamp weighs the floor and an old one never drops below it")
    void favoriteFloorWeight() {
        List<Product> productos = catalogo();
        String url = "https://nvme/00000";
        var sinFecha = TasteProfile.construir(List.of(), List.of(new TasteProfile.Favorito(url, null)), productos,
                AHORA, ImageEmbeddingIndex.sinDatos());
        var viejo = TasteProfile.construir(List.of(),
                List.of(new TasteProfile.Favorito(url, AHORA.minusSeconds(86_400L * 365))), productos, AHORA,
                ImageEmbeddingIndex.sinDatos());
        var fresco = TasteProfile.construir(List.of(), List.of(new TasteProfile.Favorito(url, AHORA)), productos,
                AHORA, ImageEmbeddingIndex.sinDatos());
        assertThat(sinFecha.pesosTexto().get(url)).isEqualTo(1.5);
        assertThat(viejo.pesosTexto().get(url)).isEqualTo(1.5);
        assertThat(fresco.pesosTexto().get(url)).isEqualTo(3.0);
    }

    @Test
    @DisplayName("an events-only build with an empty favorites list equals the old overload")
    void emptyFavoritesChangeNothing() {
        List<Product> productos = catalogo();
        var eventos = likes(productos, "https://ropa/", 6);
        var viejo = TasteProfile.construir(eventos, productos, AHORA, ImageEmbeddingIndex.sinDatos());
        var nuevo = TasteProfile.construir(eventos, List.of(), productos, AHORA, ImageEmbeddingIndex.sinDatos());
        assertThat(nuevo.pesosTexto()).isEqualTo(viejo.pesosTexto());
        assertThat(nuevo.rubrosAfines(4)).isEqualTo(viejo.rubrosAfines(4));
        assertThat(feed(productos, nuevo, OutfitService.FeedbackModel.empty(), 48))
                .isEqualTo(feed(productos, viejo, OutfitService.FeedbackModel.empty(), 48));
    }

    @Test
    @DisplayName("4 NVMe favorites plus 11 clothing likes put at least 2 Almacenamiento in the first 24")
    void measuredShapeSurfacesSecondRubro() {
        List<Product> productos = catalogo();
        var perfil = TasteProfile.construir(likes(productos, "https://ropa/", 11),
                favoritos(productos, "https://nvme/", 4), productos, AHORA, ImageEmbeddingIndex.sinDatos());
        assertThat(perfil.rubrosAfines(4)).extracting(TasteProfile.RubroAfin::rubro)
                .contains("tecnologia", "indumentaria");
        var excluidos = new java.util.HashSet<String>();
        favoritos(productos, "https://nvme/", 4).forEach(f -> excluidos.add(f.url()));
        var modelo = new OutfitService.FeedbackModel(excluidos, java.util.Map.of(), java.util.Set.of());
        List<Product> primeros = feed(productos, perfil, modelo, 24);
        assertThat(primeros).hasSize(24);
        assertThat(almacenamiento(primeros)).isGreaterThanOrEqualTo(2);
        assertThat(primeros).extracting(Product::url).doesNotContainAnyElementsOf(excluidos);
        assertThat(primeros).extracting(Product::url).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("a single liked rubro reserves slots for its liked node")
    void singleRubroReservesItsLikedNode() {
        List<Product> productos = catalogo();
        var perfil = TasteProfile.construir(likes(productos, "https://ropa/", 8), productos, AHORA);
        assertThat(perfil.rubrosAfines(4)).extracting(TasteProfile.RubroAfin::rubro)
                .containsExactly("indumentaria");
        var s = new FeedReranker.Solicitud(productos, productos, OutfitService.FeedbackModel.empty(), perfil,
                USUARIO, AHORA, true, true);
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(), perfil,
                true, null, null, null);
        assertThat(pool.reservas()).hasSize(1);
        assertThat(pool.reservas().get(0).rubro()).isEqualTo("indumentaria");
        assertThat(pool.reservas().get(0).productos().get(0).categoria()).isEqualTo("C0");
        assertThat(reranker.pagina(s, 0, 48).productos()).hasSize(48);
    }

    @Test
    @DisplayName("an empty profile produces no reservations")
    void emptyProfileNoReservations() {
        List<Product> productos = catalogo();
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(),
                TasteProfile.sinDatos(), true, null, null, null);
        assertThat(pool.reservas()).isEmpty();
    }

    @Test
    @DisplayName("two afin rubros yield one bounded reservation per rubro, best first")
    void reservationShape() {
        List<Product> productos = catalogo();
        var perfil = TasteProfile.construir(likes(productos, "https://ropa/", 11),
                favoritos(productos, "https://nvme/", 4), productos, AHORA, ImageEmbeddingIndex.sinDatos());
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(), perfil,
                true, null, null, null);
        assertThat(pool.reservas()).hasSize(2);
        for (CandidateSources.Reserva reserva : pool.reservas()) {
            assertThat(reserva.productos()).hasSizeLessThanOrEqualTo((CandidateSources.MAX_NODOS_RESERVA + 1) * CandidateSources.K_NODO);
            assertThat(reserva.productos()).extracting(Product::rubro).containsOnly(reserva.rubro());
            assertThat(reserva.masa()).isPositive();
        }
        assertThat(pool.reservas()).extracting(CandidateSources.Reserva::rubro)
                .containsExactly("indumentaria", "tecnologia");
    }

    @Test
    @DisplayName("a rubro touched only by dwell impressions gets no reservation")
    void impressionsOnlyRubroHasNoReservation() {
        List<Product> productos = catalogo();
        List<RecomendacionEventoRegistrado> eventos = new ArrayList<>(likes(productos, "https://ropa/", 8));
        for (Product p : productos) {
            if (p.url().startsWith("https://nvme/") && eventos.size() < 20) {
                eventos.add(new RecomendacionEventoRegistrado(USUARIO, p.url(), "impresion", 5000, null, AHORA));
            }
        }
        var perfil = TasteProfile.construir(eventos, productos, AHORA);
        assertThat(perfil.rubrosAfines(4)).extracting(TasteProfile.RubroAfin::rubro)
                .containsExactly("indumentaria");
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(), perfil,
                true, null, null, null);
        assertThat(pool.reservas()).extracting(CandidateSources.Reserva::rubro).containsExactly("indumentaria");
    }

    @Test
    @DisplayName("inside a rubro, a category with favorite mass beats a cheaper item of an untouched category")
    void categoryWithMassBeatsCheaperUntouchedCategory() {
        List<Product> productos = new ArrayList<>(catalogo());
        productos.removeIf(p -> p.url().startsWith("https://nvme/") && p.url().compareTo("https://nvme/00010") >= 0);
        for (Product p : productos) {
            if (p.url().startsWith("https://nvme/")) {
                productos.set(productos.indexOf(p), conMarca(p, "Kingston"));
            }
        }
        Product conMasa = conMarca(nvme(900, 99), "Otra");
        Product barato = Product.builder().sitio("T").nombre("Videojuego").precio(1000).url("https://juego/1")
                .imagenUrl("jg1").categoria("Videojuego").talles(List.of()).marca("Kingston").rubro("tecnologia")
                .ml(new Product.MlScore(0, List.of(), false, "estable", 0, 0.0, "standard")).build();
        productos.add(conMasa);
        productos.add(barato);
        var perfil = TasteProfile.construir(likes(productos, "https://ropa/", 11),
                favoritos(productos, "https://nvme/", 4), productos, AHORA, ImageEmbeddingIndex.sinDatos());
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(), perfil,
                true, null, null, null);
        var tecnologia = pool.reservas().stream().filter(r -> "tecnologia".equals(r.rubro())).findFirst()
                .orElseThrow();
        int conMasaEn = tecnologia.productos().indexOf(conMasa);
        int baratoEn = tecnologia.productos().indexOf(barato);
        assertThat(conMasaEn).isGreaterThanOrEqualTo(0);
        assertThat(baratoEn).isGreaterThanOrEqualTo(0);
        assertThat(conMasaEn).isLessThan(baratoEn);
    }

    private static Product conMarca(Product p, String marca) {
        return p.toBuilder().marca(marca).build();
    }

    @Test
    @DisplayName("deficit allocation gives every reservation slot of the first page to the under-served rubro")
    void deficitAllocationFollowsTheMass() {
        List<Product> productos = catalogo();
        var perfil = TasteProfile.construir(likes(productos, "https://ropa/", 9),
                favoritos(productos, "https://nvme/", 5), productos, AHORA, ImageEmbeddingIndex.sinDatos());
        List<Product> primeros = feed(productos, perfil, OutfitService.FeedbackModel.empty(), 24);
        for (int posicion : new int[]{2, 8, 14, 20}) {
            assertThat(primeros.get(posicion).categoria()).isEqualTo("Almacenamiento");
        }
    }

    @Test
    @DisplayName("an over-served rubro gets no reservation slot")
    void overServedRubroGetsNoSlot() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 600; i++) productos.add(ropa(i, 70 + (i * 37) % 30));
        for (int i = 0; i < 60; i++) {
            productos.add(nvme(i, 5).toBuilder().categoria("A" + i % 8).build());
        }
        var eventos = new ArrayList<>(likes(productos, "https://ropa/", 6));
        eventos.addAll(likes(productos, "https://nvme/", 6));
        var perfil = TasteProfile.construir(eventos, productos, AHORA);
        List<Product> primeros = feed(productos, perfil, OutfitService.FeedbackModel.empty(), 24);
        assertThat(primeros.subList(0, 2)).extracting(Product::rubro).containsOnly("tecnologia");
        assertThat(primeros.get(2).rubro()).isEqualTo("indumentaria");
        assertThat(primeros.get(8).rubro()).isEqualTo("indumentaria");
    }

    private static Product tec(String url, String categoria, int scoreP) {
        return Product.builder().sitio("T").nombre("Item " + url).precio(1000).url(url).imagenUrl(url)
                .categoria(categoria).talles(List.of()).marca("B" + url.hashCode() % 9)
                .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard"))
                .rubro("tecnologia").build();
    }

    private CandidateSources.Reserva reservaConDosNodos() {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < 300; i++) productos.add(ropa(i, 20 + (i * 37) % 50));
        for (int i = 0; i < 80; i++) productos.add(tec("https://tec/reloj/" + i, "Reloj", 30));
        for (int i = 0; i < 10; i++) productos.add(tec("https://tec/alm/" + i, "Almacenamiento", 80));
        for (int i = 0; i < 10; i++) productos.add(tec("https://tec/cable/" + i, "Cable", 10));
        var eventos = new ArrayList<>(likes(productos, "https://ropa/", 11));
        eventos.addAll(likes(productos, "https://tec/reloj/", 2));
        var perfil = TasteProfile.construir(eventos, favoritos(productos, "https://tec/alm/", 3), productos, AHORA,
                ImageEmbeddingIndex.sinDatos());
        var pool = new CandidateSources(servicio).generar(productos, OutfitService.FeedbackModel.empty(), perfil,
                true, null, null, null);
        return pool.reservas().stream().filter(r -> "tecnologia".equals(r.rubro())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("a lighter touched node still reaches the reservation when the heavier node has over 60 products")
    void lighterNodeIsNotCrowdedOut() {
        List<Product> productos = reservaConDosNodos().productos();
        assertThat(productos.subList(0, 2)).extracting(Product::categoria).containsExactly("Reloj", "Almacenamiento");
    }

    @Test
    @DisplayName("the reservation interleaves nodes by mass, heavier first, then the rest of the rubro")
    void nodesInterleaveThenRest() {
        List<Product> productos = reservaConDosNodos().productos();
        List<String> categorias = productos.stream().map(Product::categoria).toList();
        assertThat(categorias.subList(0, 4)).containsExactly("Reloj", "Almacenamiento", "Reloj", "Almacenamiento");
        int primeroDelResto = categorias.indexOf("Cable");
        assertThat(primeroDelResto).isGreaterThan(categorias.lastIndexOf("Almacenamiento"));
        assertThat(categorias.subList(0, primeroDelResto)).containsOnly("Reloj", "Almacenamiento");
        assertThat(productos).hasSizeLessThanOrEqualTo(
                (CandidateSources.MAX_NODOS_RESERVA + 1) * CandidateSources.K_NODO);
    }

    @Test
    @DisplayName("reservation slots never replace an exploration slot")
    void reservationSlotsAvoidExploration() {
        assertThat(FeedReranker.CADA_RESERVA / 2 - 1).isEqualTo(2);
        for (int tamanio = 0; tamanio < 500; tamanio++) {
            boolean reserva = tamanio % FeedReranker.CADA_RESERVA == FeedReranker.CADA_RESERVA / 2 - 1;
            boolean exploracion = tamanio % FeedReranker.CADA_EXPLORACION == FeedReranker.CADA_EXPLORACION - 1;
            assertThat(reserva && exploracion).isFalse();
        }
    }
}

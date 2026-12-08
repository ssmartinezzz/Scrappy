package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import ar.scraper.pcs.ProductosConAtributos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Every trait of a product scores: name words, subcategory and sport enter the profile affinity")
class TextoEnElPuntajeTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private final RecommendationService servicio = new RecommendationService();
    private final FeedReranker reranker = new FeedReranker(servicio);

    private static Product juguete(String nombre, int i) {
        return Product.builder().sitio("S" + i % 7).nombre(nombre).precio(1000)
                .url(String.format("https://j/%s/%03d", nombre.split(" ")[0].toLowerCase(), i))
                .imagenUrl("j" + nombre + i).categoria("Juguete").talles(List.of())
                .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard"))
                .rubro("juguetes").build();
    }

    private static Product prenda(String nombre, String categoria, String sub, int i) {
        return Product.builder().sitio("S" + i % 7).nombre(nombre).precio(1000)
                .url(String.format("https://p/%s/%s/%03d", categoria, sub, i)).imagenUrl("p" + nombre + i)
                .categoria(categoria).subCategoria(sub).genero("hombre").talles(List.of())
                .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard"))
                .rubro("indumentaria").build();
    }

    private static RecomendacionEventoRegistrado evento(Product p, String tipo) {
        return new RecomendacionEventoRegistrado(USUARIO, p.url(), tipo, null, null, AHORA);
    }

    private static List<Product> juguetes() {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            lista.add(juguete("LEGO City Set", i));
            lista.add(juguete("Barbie Dreamhouse Set", i));
            lista.add(juguete("Peluche Oso Set", i));
            lista.add(juguete("Auto Carrera Set", i));
        }
        return lista;
    }

    private static List<Product> ropa() {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            lista.add(prenda("Remera compresion termica", "Remera", "compresión", i));
            lista.add(prenda("Remera lisa basica", "Remera", "lisa", i));
            lista.add(prenda("Remera oversize urbana", "Remera", "oversize", i));
            lista.add(prenda("Medias compresion running", "Medias", "compresión", i));
            lista.add(prenda("Buzo canguro abrigado", "Buzo", "canguro", i));
            lista.add(prenda("Pantalon cargo ancho", "Pantalon", "cargo", i));
        }
        return lista;
    }

    private TasteProfile perfilConTexto(List<Product> catalogo, Product gusta, Product noGusta) {
        var base = TasteProfile.construir(List.of(evento(gusta, "like"), evento(noGusta, "dislike")), catalogo, AHORA);
        var indice = new TextSimilarityIndex(catalogo);
        var texto = CandidateSources.Texto.de(indice, base);
        assertThat(texto).isNotNull();
        return texto.aplicar(base);
    }

    private List<Product> ranking(List<Product> catalogo, TasteProfile perfil) {
        return servicio.rankPagina(catalogo, OutfitService.FeedbackModel.empty(), perfil, 0, catalogo.size(), true)
                .productos();
    }

    private static int posicion(List<Product> orden, Product p) {
        return orden.indexOf(p);
    }

    @Test
    @DisplayName("like a LEGO and dislike a Barbie: LEGO-named toys above untouched ones, Barbie-named below, nobody punished by more than the text term")
    void legoYBarbie() {
        List<Product> catalogo = juguetes();
        Product lego = catalogo.get(0);
        Product barbie = catalogo.get(1);
        TasteProfile perfil = perfilConTexto(catalogo, lego, barbie);

        List<Product> orden = ranking(catalogo, perfil);
        List<Product> otrosLego = catalogo.stream().filter(p -> p.nombre().startsWith("LEGO") && p != lego).toList();
        List<Product> otrosBarbie = catalogo.stream().filter(p -> p.nombre().startsWith("Barbie") && p != barbie).toList();
        List<Product> neutros = catalogo.stream()
                .filter(p -> p.nombre().startsWith("Peluche") || p.nombre().startsWith("Auto")).toList();

        int peorLego = otrosLego.stream().mapToInt(p -> posicion(orden, p)).max().orElseThrow();
        int mejorNeutro = neutros.stream().mapToInt(p -> posicion(orden, p)).min().orElseThrow();
        int peorNeutro = neutros.stream().mapToInt(p -> posicion(orden, p)).max().orElseThrow();
        int mejorBarbie = otrosBarbie.stream().mapToInt(p -> posicion(orden, p)).min().orElseThrow();
        assertThat(peorLego).isLessThan(mejorNeutro);
        assertThat(mejorBarbie).isGreaterThan(peorNeutro);
        for (Product p : neutros) assertThat(perfil.afinidad(p)).isBetween(-0.35, 0.35);
        for (Product p : otrosLego) assertThat(perfil.afinidad(p)).isGreaterThan(0.0);
        for (Product p : otrosBarbie) assertThat(perfil.afinidad(p)).isLessThan(0.0);
    }

    @Test
    @DisplayName("like a compression shirt and dislike a plain one: compression shirts AND socks above untouched items, plain shirts below")
    void compresionYLisa() {
        List<Product> catalogo = ropa();
        Product compresion = catalogo.get(0);
        Product lisa = catalogo.get(1);
        TasteProfile perfil = perfilConTexto(catalogo, compresion, lisa);

        List<Product> orden = ranking(catalogo, perfil);
        List<Product> compresiones = catalogo.stream()
                .filter(p -> "compresión".equals(p.subCategoria()) && p != compresion).toList();
        List<Product> neutros = catalogo.stream().filter(p -> List.of("oversize", "canguro", "cargo")
                .contains(p.subCategoria())).toList();
        List<Product> lisas = catalogo.stream().filter(p -> "lisa".equals(p.subCategoria()) && p != lisa).toList();

        assertThat(compresiones).anyMatch(p -> "Medias".equals(p.categoria()));
        int peorCompresion = compresiones.stream().mapToInt(p -> posicion(orden, p)).max().orElseThrow();
        int mejorNeutro = neutros.stream().mapToInt(p -> posicion(orden, p)).min().orElseThrow();
        int peorNeutro = neutros.stream().mapToInt(p -> posicion(orden, p)).max().orElseThrow();
        int mejorLisa = lisas.stream().mapToInt(p -> posicion(orden, p)).min().orElseThrow();
        assertThat(peorCompresion).isLessThan(mejorNeutro);
        assertThat(mejorLisa).isGreaterThan(peorNeutro);
    }

    @Test
    @DisplayName("the feed's first page of 24 carries compression items and no plain shirts")
    void primeraPaginaDelFeed() {
        List<Product> catalogo = ropa();
        var base = TasteProfile.construir(List.of(evento(catalogo.get(0), "like"), evento(catalogo.get(1), "dislike")),
                catalogo, AHORA);
        var solicitud = new FeedReranker.Solicitud(catalogo, catalogo, OutfitService.FeedbackModel.empty(), base,
                USUARIO, AHORA, true, true);
        var adicionales = new FeedReranker.Adicionales(new TextSimilarityIndex(catalogo), null);

        List<Product> pagina = reranker.rankear(solicitud, adicionales, 24).productos().subList(0, 24);

        assertThat(pagina.stream().filter(p -> "compresión".equals(p.subCategoria())).count()).isGreaterThanOrEqualTo(4);
        assertThat(pagina.stream().filter(p -> "lisa".equals(p.subCategoria()))).isEmpty();
    }

    @Test
    @DisplayName("without a text index the feed is the same as before: the affinity ignores the text term")
    void sinIndiceNoCambia() {
        List<Product> catalogo = juguetes();
        var base = TasteProfile.construir(List.of(evento(catalogo.get(0), "like"), evento(catalogo.get(1), "dislike")),
                catalogo, AHORA);
        var sinTexto = new TextSimilarityIndex(List.of());

        assertThat(CandidateSources.Texto.de(sinTexto, base)).isNull();
        assertThat(CandidateSources.Texto.de(null, base)).isNull();
        assertThat(base.conTexto(sinTexto, new double[0], 1.0)).isSameAs(base);
        assertThat(base.afinidad(catalogo.get(8))).isEqualTo(0.0);
    }

    @Test
    @DisplayName("a profile without positive text mass leaves the text term at zero")
    void sinMasaPositiva() {
        List<Product> catalogo = juguetes();
        var soloDislike = TasteProfile.construir(List.of(evento(catalogo.get(1), "dislike")), catalogo, AHORA);

        assertThat(CandidateSources.Texto.de(new TextSimilarityIndex(catalogo), soloDislike)).isNull();
    }

    @Test
    @DisplayName("calibration: the mean maps to 0, two deviations to the clip, a product outside the index to 0")
    void calibracion() {
        List<Product> catalogo = juguetes();
        var base = TasteProfile.construir(List.of(evento(catalogo.get(0), "like")), catalogo, AHORA);
        var indice = new TextSimilarityIndex(catalogo);
        double[] puntajes = new double[catalogo.size()];
        for (int i = 0; i < puntajes.length; i++) puntajes[i] = i % 2 == 0 ? 0.5 : -0.5;
        var calibrado = base.conTexto(indice, puntajes, 1.0);
        Product afuera = juguete("Otro Set", 999);

        assertThat(calibrado).isNotSameAs(base);
        assertThat(calibrado.afinidad(catalogo.get(0))).isBetween(-1.0, 1.0);
        assertThat(calibrado.afinidad(afuera)).isEqualTo(base.afinidad(afuera) + 0.0, org.assertj.core.data.Offset.offset(0.5));
        assertThat(base.conTexto(indice, new double[catalogo.size()], 1.0)).isSameAs(base);
    }

    @Test
    @DisplayName("tokens: deporte is indexed, blanks and sentinels are not, rubro is not a token")
    void tokensDeporteYRubro() {
        Product conDeporte = Product.builder().sitio("S").nombre("Pelota").precio(1).url("https://t/1")
                .categoria("Pelota").deporte("Futbol").rubro("deportes").talles(List.of()).build();
        Product sinNada = Product.builder().sitio("S").nombre("Cosa").precio(1).url("https://t/2")
                .categoria("Cosa").deporte("DESCONOCIDA").rubro(" ").talles(List.of()).build();
        var indice = new TextSimilarityIndex(List.of(conDeporte, sinNada));

        assertThat(indice.vectorDe("https://t/1").keySet()).contains("d:futbol", "c:pelota").doesNotContain("r:deportes");
        assertThat(indice.vectorDe("https://t/2").keySet()).noneMatch(t -> t.startsWith("d:"));
    }

    private static Product disco(String capacidad, int i) {
        return ProductosConAtributos.de(Product.builder().sitio("S" + i % 7)
                .nombre("SSD M.2 NVMe " + capacidad + " Gen3").precio(1000)
                .url(String.format("https://d/%s/%03d", capacidad, i)).imagenUrl("d" + capacidad + i)
                .categoria("Almacenamiento").talles(List.of())
                .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard"))
                .rubro("tecnologia").build());
    }

    @Test
    @DisplayName("capacity is a trait: like 1 TB and dislike 128 GB lifts 1, 2 and 4 TB, barely lifts 500 GB, sinks 128 GB")
    void capacidadComoRasgo() {
        List<Product> catalogo = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            for (String c : List.of("128GB", "250GB", "500GB", "1TB", "2TB", "4TB")) catalogo.add(disco(c, i));
        }
        Product gusta = catalogo.stream().filter(p -> p.nombre().contains("1TB")).findFirst().orElseThrow();
        Product noGusta = catalogo.stream().filter(p -> p.nombre().contains("128GB")).findFirst().orElseThrow();
        TasteProfile perfil = perfilConTexto(catalogo, gusta, noGusta);

        List<Product> orden = ranking(catalogo, perfil);
        java.util.function.Function<String, List<Product>> grupo = c -> catalogo.stream()
                .filter(p -> p.nombre().contains(c) && p != gusta && p != noGusta).toList();
        java.util.function.BiFunction<String, Boolean, Integer> extremo = (c, mejor) -> {
            var posiciones = grupo.apply(c).stream().mapToInt(p -> posicion(orden, p));
            return mejor ? posiciones.min().orElseThrow() : posiciones.max().orElseThrow();
        };

        for (String alto : List.of("1TB", "2TB", "4TB")) {
            assertThat(perfil.afinidad(grupo.apply(alto).get(0))).as(alto).isGreaterThan(0.0);
            assertThat(extremo.apply(alto, false)).as(alto).isLessThan(extremo.apply("500GB", true));
        }
        assertThat(extremo.apply("500GB", false)).isLessThan(extremo.apply("128GB", true));
        assertThat(extremo.apply("250GB", false)).isLessThan(extremo.apply("128GB", true));
        assertThat(perfil.afinidad(grupo.apply("128GB").get(0))).isLessThan(0.0);
    }

    @Test
    @DisplayName("capacity tokens: own bucket plus the ladder up to it; no level, no bucket, no tokens")
    void tokensDeCapacidad() {
        Product ssd = disco("1TB", 0);
        Product ram = ProductosConAtributos.de(Product.builder().sitio("S").nombre("Memoria RAM DDR4 16GB 3200MHz")
                .precio(1).url("https://t/ram").categoria("RAM").rubro("tecnologia").talles(List.of()).build());
        Product mouse = Product.builder().sitio("S").nombre("Mouse gamer 1TB").precio(1).url("https://t/mouse")
                .categoria("Mouse").rubro("tecnologia").talles(List.of()).build();
        Product sinCapacidad = Product.builder().sitio("S").nombre("SSD sin dato").precio(1).url("https://t/sin")
                .categoria("Almacenamiento").rubro("tecnologia").talles(List.of()).build();
        var indice = new TextSimilarityIndex(List.of(ssd, ram, mouse, sinCapacidad));

        assertThat(indice.vectorDe(ssd.url()).keySet()).contains("k:almacenamiento:1tb",
                "k:almacenamiento:>=128gb", "k:almacenamiento:>=250gb", "k:almacenamiento:>=500gb",
                "k:almacenamiento:>=1tb").doesNotContain("k:almacenamiento:>=2tb");
        assertThat(indice.vectorDe(ram.url()).keySet()).anyMatch(t -> t.startsWith("k:ram:"));
        assertThat(indice.vectorDe(mouse.url()).keySet()).noneMatch(t -> t.startsWith("k:"));
        assertThat(indice.vectorDe(sinCapacidad.url()).keySet()).noneMatch(t -> t.startsWith("k:"));
    }

    @Test
    @DisplayName("the index takes its trait extractors as a list; an empty list leaves only name words")
    void extractoresInyectables() {
        Product p = prenda("Remera lisa", "Remera", "lisa", 1);
        var soloNombre = new TextSimilarityIndex(List.of(p), List.of());

        assertThat(soloNombre.vectorDe(p.url()).keySet()).containsExactlyInAnyOrder("remera", "lisa");
    }
}

package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("TasteProfile")
class TasteProfileTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();
    private static final String RUBRO = "tecnologia";

    private static Product producto(String url, String rubro, String categoria, String sub, String marca,
                                    Product.VisualAttrs visual) {
        return Product.builder()
                .sitio("TestSitio").nombre("Item " + url).precio(1000).url(url).imagenUrl("img")
                .categoria(categoria).subCategoria(sub).genero("hombre").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca(marca).rubro(rubro).visual(visual).build();
    }

    private static Product tech(String url, String categoria, String sub, String marca) {
        return producto(url, RUBRO, categoria, sub, marca, null);
    }

    private static RecomendacionEventoRegistrado ev(String url, String tipo, Integer dwell, Instant cuando) {
        return new RecomendacionEventoRegistrado(USUARIO, url, tipo, dwell, null, cuando);
    }

    private static TasteProfile perfil(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo) {
        return TasteProfile.construir(eventos, catalogo, AHORA);
    }

    @Test
    @DisplayName("an empty profile gives zero affinity to every product")
    void emptyProfileIsNeutral() {
        var p = TasteProfile.construir(List.of(), List.of(tech("u1", "Mouse", "Gamer", "Logitech")), AHORA);

        assertThat(p.vacio()).isTrue();
        assertThat(p.afinidad(tech("u1", "Mouse", "Gamer", "Logitech"))).isZero();
        assertThat(TasteProfile.sinDatos().afinidad(tech("x", "Mouse", null, null))).isZero();
    }

    @Test
    @DisplayName("a like on a product raises the affinity of its taxonomy and brand")
    void likeRaisesAffinity() {
        Product liked = tech("u1", "Mouse", "Gamer", "Logitech");
        var p = perfil(List.of(ev("u1", "like", null, AHORA)), List.of(liked));

        assertThat(p.vacio()).isFalse();
        assertThat(p.afinidad(liked)).isPositive();
        assertThat(p.afinidad(tech("u2", "Mouse", "Gamer", "Logitech"))).isEqualTo(p.afinidad(liked));
        assertThat(p.afinidad(tech("u3", "Teclado", null, "Otra"))).isPositive().isLessThan(p.afinidad(liked));
        assertThat(p.afinidad(producto("u4", "hogar", "Sillon", null, "Otra", null))).isZero();
    }

    @Test
    @DisplayName("a dislike gives negative affinity")
    void dislikeIsNegative() {
        Product vetado = tech("u1", "Mouse", "Gamer", "Logitech");
        var p = perfil(List.of(ev("u1", "dislike", null, AHORA)), List.of(vetado));

        assertThat(p.afinidad(vetado)).isNegative().isGreaterThanOrEqualTo(-1.0);
    }

    @Test
    @DisplayName("an event fourteen days old weighs half of a fresh one and the shrinkage keeps it monotone")
    void decayHalvesAtFourteenDays() {
        Product producto = tech("u1", "Mouse", null, null);
        Instant viejo = AHORA.minus(Duration.ofDays(14));
        double fresco = perfil(List.of(ev("u1", "like", null, AHORA.minus(Duration.ofDays(1)))), List.of(producto))
                .afinidad(producto);
        double mitad = perfil(List.of(ev("u1", "like", null, viejo)), List.of(producto))
                .afinidad(producto);

        double sinDecaer = PerfilReferencia.rubroYCategoria(6.0 * PerfilReferencia.decaimiento(1.0));
        double decaido = PerfilReferencia.rubroYCategoria(6.0 * 0.5);
        assertThat(fresco).isCloseTo(sinDecaer, within(1e-9));
        assertThat(mitad).isCloseTo(decaido, within(1e-9));
        assertThat(mitad).isLessThan(fresco);
    }

    @Test
    @DisplayName("events within thirty minutes of the newest one weigh double")
    void sessionDoublesWeight() {
        Product producto = tech("u1", "Mouse", null, null);
        Instant lejano = AHORA;
        var sesion = perfil(List.of(ev("u1", "ver", null, lejano), ev("x", "ver", null, lejano)), List.of(producto));
        var fuera = perfil(List.of(ev("u1", "ver", null, lejano.minus(Duration.ofMinutes(31))),
                ev("x", "ver", null, lejano)), List.of(producto));

        assertThat(sesion.afinidad(producto)).isCloseTo(PerfilReferencia.rubroYCategoria(4.0), within(1e-9));
        assertThat(fuera.afinidad(producto)).isCloseTo(
                PerfilReferencia.rubroYCategoria(2.0 * Math.pow(0.5, (31.0 / 60 / 24) / 14)), within(1e-9));
        assertThat(sesion.afinidad(producto)).isGreaterThan(fuera.afinidad(producto));
    }

    @Test
    @DisplayName("a subcategory without evidence inherits the shrunk category affinity")
    void subcategoryBacksOffToCategory() {
        Product conEvidencia = tech("u1", "Mouse", "Gamer", null);
        Product sinEvidencia = tech("u2", "Mouse", "Oficina", null);
        Product sinCategoria = tech("u3", "Teclado", "Mecanico", null);
        var p = perfil(List.of(ev("u1", "like", null, AHORA)), List.of(conEvidencia));

        double rubro = 6.0 / (6.0 + 3.0);
        double categoria = (6.0 + 3.0 * rubro) / (6.0 + 3.0);
        double sub = (6.0 + 3.0 * categoria) / (6.0 + 3.0);
        assertThat(p.afinidad(sinEvidencia)).isCloseTo(0.6 * categoria, within(1e-9));
        assertThat(p.afinidad(conEvidencia)).isCloseTo(0.6 * sub, within(1e-9));
        assertThat(p.afinidad(sinCategoria)).isCloseTo(0.6 * rubro, within(1e-9));
    }

    @Test
    @DisplayName("events for urls missing from the catalog are ignored")
    void unknownUrlsIgnored() {
        var p = perfil(List.of(ev("desconocida", "like", null, AHORA)), List.of(tech("u1", "Mouse", null, null)));

        assertThat(p.vacio()).isTrue();
        assertThat(p.afinidad(tech("u1", "Mouse", null, null))).isZero();
    }

    @Test
    @DisplayName("an impression under two seconds of dwell adds nothing, one over adds a little")
    void shortImpressionIgnored() {
        Product producto = tech("u1", "Mouse", null, null);

        assertThat(perfil(List.of(ev("u1", "impresion", 1999, AHORA)), List.of(producto)).vacio()).isTrue();
        assertThat(perfil(List.of(ev("u1", "impresion", null, AHORA)), List.of(producto)).vacio()).isTrue();
        assertThat(perfil(List.of(ev("u1", "impresion", 2000, AHORA)), List.of(producto)).afinidad(producto))
                .isPositive();
    }

    @Test
    @DisplayName("visual attributes count only for indumentaria")
    void visualAttributesOnlyForClothing() {
        var visual = new Product.VisualAttrs("", "estampado", "en v", "rojo");
        Product prenda = producto("u1", "indumentaria", "Remera", null, null, visual);
        Product otra = producto("u2", "indumentaria", "Buzo", null, null, visual);
        Product noPrenda = producto("u3", RUBRO, "Mouse", null, null, visual);
        Product noPrendaGemela = producto("u4", RUBRO, "Mouse", null, null, visual);

        var ropa = perfil(List.of(ev("u1", "like", null, AHORA)), List.of(prenda));
        var tecnologia = perfil(List.of(ev("u3", "like", null, AHORA)), List.of(noPrenda));

        assertThat(ropa.afinidad(otra)).isCloseTo(0.6 * (6.0 / 9.0) + 0.15 * (6.0 / 9.0), within(1e-9));
        assertThat(tecnologia.afinidad(noPrendaGemela))
                .isCloseTo(PerfilReferencia.rubroYCategoria(6.0), within(1e-9));
    }

    @Test
    @DisplayName("the affinity stays inside [-1, 1] under heavy evidence")
    void affinityIsClamped() {
        Product producto = tech("u1", "Mouse", "Gamer", "Logitech");
        var eventos = new java.util.ArrayList<RecomendacionEventoRegistrado>();
        for (int i = 0; i < 200; i++) eventos.add(ev("u1", "like", null, AHORA));
        var p = perfil(eventos, List.of(producto));

        assertThat(p.afinidad(producto)).isLessThanOrEqualTo(1.0).isGreaterThan(0.8);
    }

    private static final class PerfilReferencia {
        static double decaimiento(double dias) {
            return Math.pow(0.5, dias / 14.0);
        }

        static double rubroYCategoria(double sumaEvidencia) {
            double rubro = sumaEvidencia / (sumaEvidencia + 3.0);
            double categoria = (sumaEvidencia + 3.0 * rubro) / (sumaEvidencia + 3.0);
            return 0.6 * categoria;
        }
    }
}

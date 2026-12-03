package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TasteProfile — image embedding centroid")
class TasteProfileEmbeddingTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();
    private static final int DIM = 64;

    private static Product producto(String url, String rubro, String imagen) {
        return Product.builder()
                .sitio("TestSitio").nombre("Item " + url).precio(1000).url(url).imagenUrl(imagen)
                .categoria("Remera").genero("hombre").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("Marca").rubro(rubro).build();
    }

    private static RecomendacionEventoRegistrado ev(String url, String tipo) {
        return new RecomendacionEventoRegistrado(USUARIO, url, tipo, null, null, AHORA);
    }

    private static final class Fixture {
        final ImageEmbeddingIndex indice;
        final float[] objetivo;
        final float[] opuesto;

        Fixture() {
            Random azar = new Random(99);
            objetivo = ImageEmbeddingIndexTestSupport.unitario(azar, DIM);
            opuesto = new float[DIM];
            for (int i = 0; i < DIM; i++) opuesto[i] = -objetivo[i];
            List<String> urls = new ArrayList<>(List.of("img-gusto", "img-parecida", "img-opuesta"));
            List<float[]> vectores = new ArrayList<>(List.of(objetivo, perturbado(objetivo, azar), opuesto));
            for (int i = 0; i < 300; i++) {
                urls.add("img-ruido" + i);
                vectores.add(ImageEmbeddingIndexTestSupport.unitario(azar, DIM));
            }
            indice = ImageEmbeddingIndexTestSupport.indice(urls.toArray(new String[0]),
                    vectores.toArray(new float[0][]));
        }

        private static float[] perturbado(float[] base, Random azar) {
            float[] ruido = ImageEmbeddingIndexTestSupport.unitario(azar, DIM);
            float[] v = new float[DIM];
            for (int i = 0; i < DIM; i++) v[i] = base[i] + 0.1f * ruido[i];
            return v;
        }
    }

    private static final Fixture F = new Fixture();
    private static final Product GUSTO = producto("p-gusto", "indumentaria", "img-gusto");
    private static final Product PARECIDA = producto("p-parecida", "indumentaria", "img-parecida");
    private static final Product OPUESTA = producto("p-opuesta", "indumentaria", "img-opuesta");
    private static final List<Product> CATALOGO = List.of(GUSTO, PARECIDA, OPUESTA);

    private static TasteProfile perfil(String tipo, ImageEmbeddingIndex indice) {
        return TasteProfile.construir(List.of(ev("p-gusto", tipo)), CATALOGO, AHORA, indice);
    }

    @Test
    @DisplayName("the fixture is calibrated and enabled")
    void fixtureIsEnabled() {
        assertThat(F.indice.habilitado()).isTrue();
    }

    @Test
    @DisplayName("a like pulls a visually similar product above a dissimilar one with identical taxonomy and brand")
    void likePullsSimilarAbove() {
        var p = perfil("like", F.indice);

        assertThat(p.afinidad(PARECIDA)).isGreaterThan(p.afinidad(OPUESTA));
        assertThat(p.afinidad(PARECIDA)).isGreaterThan(perfil("like", ImageEmbeddingIndex.sinDatos()).afinidad(PARECIDA));
        assertThat(p.afinidad(OPUESTA)).isLessThan(perfil("like", ImageEmbeddingIndex.sinDatos()).afinidad(OPUESTA));
    }

    @Test
    @DisplayName("a dislike pushes the visually similar product down")
    void dislikePushesSimilarDown() {
        var p = perfil("dislike", F.indice);

        assertThat(p.afinidad(PARECIDA)).isLessThan(p.afinidad(OPUESTA));
        assertThat(p.afinidad(PARECIDA)).isLessThan(perfil("dislike", ImageEmbeddingIndex.sinDatos()).afinidad(PARECIDA));
    }

    @Test
    @DisplayName("without an index the scores equal the ones of the plain factory")
    void noIndexEqualsPlainFactory() {
        var eventos = List.of(ev("p-gusto", "like"), ev("p-opuesta", "dislike"));
        var plano = TasteProfile.construir(eventos, CATALOGO, AHORA);
        var sinIndice = TasteProfile.construir(eventos, CATALOGO, AHORA, ImageEmbeddingIndex.sinDatos());
        var nulo = TasteProfile.construir(eventos, CATALOGO, AHORA, null);

        for (Product p : CATALOGO) {
            assertThat(sinIndice.afinidad(p)).isEqualTo(plano.afinidad(p));
            assertThat(nulo.afinidad(p)).isEqualTo(plano.afinidad(p));
        }
    }

    @Test
    @DisplayName("a product without a slot, or outside indumentaria, uses the plain mix")
    void productWithoutSlotUsesPlainMix() {
        var conIndice = perfil("like", F.indice);
        var plano = perfil("like", ImageEmbeddingIndex.sinDatos());
        Product sinSlot = producto("p-x", "indumentaria", "img-desconocida");
        Product sinImagen = producto("p-y", "indumentaria", null);
        Product otroRubro = producto("p-z", "tecnologia", "img-parecida");

        assertThat(conIndice.afinidad(sinSlot)).isEqualTo(plano.afinidad(sinSlot));
        assertThat(conIndice.afinidad(sinImagen)).isEqualTo(plano.afinidad(sinImagen));
        assertThat(conIndice.afinidad(otroRubro)).isEqualTo(plano.afinidad(otroRubro));
    }

    @Test
    @DisplayName("events on non-indumentaria products or on products without a slot create no centroid")
    void noCentroidWithoutEmbeddedEvidence() {
        Product tech = producto("p-tech", "tecnologia", "img-gusto");
        Product desconocido = producto("p-des", "indumentaria", "img-desconocida");
        var catalogo = List.of(tech, desconocido, PARECIDA);
        var eventos = List.of(ev("p-tech", "like"), ev("p-des", "like"));
        var conIndice = TasteProfile.construir(eventos, catalogo, AHORA, F.indice);
        var plano = TasteProfile.construir(eventos, catalogo, AHORA);

        assertThat(conIndice.afinidad(PARECIDA)).isEqualTo(plano.afinidad(PARECIDA));
    }

    @Test
    @DisplayName("a like and a dislike on the same image cancel the centroid")
    void cancelledCentroidIsDropped() {
        var eventos = List.of(ev("p-gusto", "favorito"), ev("p-gusto", "dislike"));
        var conIndice = TasteProfile.construir(eventos, CATALOGO, AHORA, F.indice);
        var plano = TasteProfile.construir(eventos, CATALOGO, AHORA);

        assertThat(conIndice.afinidad(PARECIDA)).isEqualTo(plano.afinidad(PARECIDA));
    }

    @Test
    @DisplayName("the embedding term stays inside [-1, 1] so affinity stays bounded")
    void affinityStaysBounded() {
        var p = perfil("like", F.indice);

        for (Product producto : CATALOGO) assertThat(p.afinidad(producto)).isBetween(-1.0, 1.0);
    }
}

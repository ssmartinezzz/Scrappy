package ar.scraper.outfits;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static ar.scraper.outfits.ImageEmbeddingIndexTestSupport.blob;
import static ar.scraper.outfits.ImageEmbeddingIndexTestSupport.unitario;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ImageEmbeddingIndex")
class ImageEmbeddingIndexTest {

    private static final int DIM = 768;

    static double cosenoExacto(float[] a, float[] b) {
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) dot += (double) a[i] * b[i];
        return dot;
    }

    @Test
    @DisplayName("cosine from the quantized index stays within 0.01 of the float cosine")
    void quantizationErrorIsBounded() {
        Random azar = new Random(7);
        var builder = ImageEmbeddingIndex.builder();
        float[][] vectores = new float[40][];
        for (int i = 0; i < vectores.length; i++) {
            vectores[i] = unitario(azar, DIM);
            assertThat(builder.agregar("u" + i, DIM, blob(vectores[i]))).isTrue();
        }
        var indice = builder.construir();

        for (int i = 1; i < vectores.length; i++) {
            double exacto = cosenoExacto(vectores[0], vectores[i]);
            assertThat(indice.coseno(indice.slot("u0"), indice.slot("u" + i))).isCloseTo(exacto, Offset.offset(0.01));
            assertThat(indice.coseno(indice.consulta(vectores[0]), indice.slot("u" + i))).isCloseTo(exacto, Offset.offset(0.01));
        }
        assertThat(indice.coseno(indice.consulta(vectores[3]), indice.slot("u3"))).isCloseTo(1.0, Offset.offset(0.01));
    }

    @Test
    @DisplayName("a dequantized vector is unit length and close to the original")
    void dequantizedVectorIsUnit() {
        float[] original = unitario(new Random(3), DIM);
        var builder = ImageEmbeddingIndex.builder();
        builder.agregar("a", DIM, blob(original));
        float[] v = builder.construir().vector(0);

        assertThat(v).hasSize(DIM);
        assertThat(cosenoExacto(v, v)).isCloseTo(1.0, Offset.offset(1e-4));
        assertThat(cosenoExacto(v, original)).isGreaterThan(0.999);
    }

    @Test
    @DisplayName("an unknown or null url has slot -1")
    void unknownUrl() {
        var builder = ImageEmbeddingIndex.builder();
        builder.agregar("a", 4, blob(new float[]{1, 0, 0, 0}));
        var indice = builder.construir();

        assertThat(indice.slot("a")).isZero();
        assertThat(indice.slot("zzz")).isEqualTo(-1);
        assertThat(indice.slot(null)).isEqualTo(-1);
    }

    @Test
    @DisplayName("an empty index is off")
    void emptyIndex() {
        var indice = ImageEmbeddingIndex.builder().construir();

        assertThat(indice.vacio()).isTrue();
        assertThat(indice.size()).isZero();
        assertThat(indice.habilitado()).isFalse();
        assertThat(indice.slot("a")).isEqualTo(-1);
        assertThat(ImageEmbeddingIndex.sinDatos().vacio()).isTrue();
    }

    @Test
    @DisplayName("a single vector cannot calibrate, so the feature stays off")
    void singleVectorIsOff() {
        var builder = ImageEmbeddingIndex.builder();
        builder.agregar("a", 4, blob(new float[]{1, 2, 3, 4}));
        var indice = builder.construir();

        assertThat(indice.size()).isEqualTo(1);
        assertThat(indice.habilitado()).isFalse();
    }

    @Test
    @DisplayName("rows with a bad blob length, a different dimension, NaN, zeros or a repeated url are skipped")
    void badRowsAreSkipped() {
        var builder = ImageEmbeddingIndex.builder();
        assertThat(builder.agregar("ok", 4, blob(new float[]{1, 0, 0, 0}))).isTrue();
        assertThat(builder.agregar("corto", 4, new byte[15])).isFalse();
        assertThat(builder.agregar("otra-dim", 8, blob(new float[8]))).isFalse();
        assertThat(builder.agregar("nan", 4, blob(new float[]{Float.NaN, 0, 0, 0}))).isFalse();
        assertThat(builder.agregar("ceros", 4, blob(new float[4]))).isFalse();
        assertThat(builder.agregar("ok", 4, blob(new float[]{0, 1, 0, 0}))).isFalse();
        assertThat(builder.agregar(null, 4, blob(new float[]{0, 1, 0, 0}))).isFalse();
        assertThat(builder.agregar("sin-blob", 4, null)).isFalse();

        assertThat(builder.construir().size()).isEqualTo(1);
    }

    @Test
    @DisplayName("calibration is deterministic and matches the cosine statistics of random vectors")
    void calibrationIsDeterministic() {
        var a = construir(11, 200, DIM);
        var b = construir(11, 200, DIM);

        assertThat(a.media()).isEqualTo(b.media());
        assertThat(a.desvio()).isEqualTo(b.desvio());
        assertThat(a.habilitado()).isTrue();
        assertThat(a.media()).isBetween(-0.05, 0.05);
        assertThat(a.desvio()).isBetween(1.0 / Math.sqrt(DIM) * 0.8, 1.0 / Math.sqrt(DIM) * 1.2);
    }

    @Test
    @DisplayName("the builder grows past its initial capacity keeping every slot")
    void growsPastInitialCapacity() {
        var indice = construir(5, 2500, 32);

        assertThat(indice.size()).isEqualTo(2500);
        assertThat(indice.slot("u2499")).isEqualTo(2499);
    }

    private static ImageEmbeddingIndex construir(long semilla, int n, int dim) {
        Random azar = new Random(semilla);
        var builder = ImageEmbeddingIndex.builder();
        for (int i = 0; i < n; i++) builder.agregar("u" + i, dim, blob(unitario(azar, dim)));
        return builder.construir();
    }
}

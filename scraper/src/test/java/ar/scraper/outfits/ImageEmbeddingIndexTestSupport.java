package ar.scraper.outfits;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

public final class ImageEmbeddingIndexTestSupport {

    private ImageEmbeddingIndexTestSupport() {}

    public static float[] unitario(Random azar, int dim) {
        float[] v = new float[dim];
        double norma = 0.0;
        for (int i = 0; i < dim; i++) {
            v[i] = (float) azar.nextGaussian();
            norma += v[i] * v[i];
        }
        float inversa = (float) (1.0 / Math.sqrt(norma));
        for (int i = 0; i < dim; i++) v[i] *= inversa;
        return v;
    }

    public static byte[] blob(float[] v) {
        ByteBuffer b = ByteBuffer.allocate(v.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float f : v) b.putFloat(f);
        return b.array();
    }

    public static ImageEmbeddingIndex indice(String[] urls, float[][] vectores) {
        var builder = ImageEmbeddingIndex.builder();
        for (int i = 0; i < urls.length; i++) builder.agregar(urls[i], vectores[i].length, blob(vectores[i]));
        return builder.construir();
    }
}

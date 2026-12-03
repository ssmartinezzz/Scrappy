package ar.scraper.outfits;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public final class ImageEmbeddingIndex {

    private static final int PARES_CALIBRACION = 20_000;
    private static final long SEMILLA_CALIBRACION = 42L;
    private static final double SIGMA_MINIMA = 1e-6;
    private static final int RANGO_INT8 = 127;
    private static final int CAPACIDAD_INICIAL = 1024;
    private static final ImageEmbeddingIndex VACIO =
            new ImageEmbeddingIndex(0, new byte[0], new float[0], Map.of(), 0.0, 0.0);

    private final int dim;
    private final byte[] datos;
    private final float[] normasInversas;
    private final Map<String, Integer> slots;
    private final double media;
    private final double desvio;

    private ImageEmbeddingIndex(int dim, byte[] datos, float[] normasInversas,
                                Map<String, Integer> slots, double media, double desvio) {
        this.dim = dim;
        this.datos = datos;
        this.normasInversas = normasInversas;
        this.slots = slots;
        this.media = media;
        this.desvio = desvio;
    }

    public static ImageEmbeddingIndex sinDatos() {
        return VACIO;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int dim;
        private byte[] datos = new byte[0];
        private float[] normasInversas = new float[CAPACIDAD_INICIAL];
        private final Map<String, Integer> slots = new HashMap<>();
        private float[] buffer;

        private Builder() {}

        public boolean agregar(String imageUrl, int dimDeclarada, byte[] blob) {
            if (imageUrl == null || blob == null || dimDeclarada <= 0 || blob.length != dimDeclarada * 4) return false;
            if (dim == 0) {
                dim = dimDeclarada;
                buffer = new float[dim];
                datos = new byte[dim * CAPACIDAD_INICIAL];
            }
            if (dimDeclarada != dim || slots.containsKey(imageUrl)) return false;
            ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(buffer);
            return cuantizar(imageUrl);
        }

        private boolean cuantizar(String imageUrl) {
            float maxAbs = 0f;
            for (float v : buffer) {
                if (Float.isNaN(v) || Float.isInfinite(v)) return false;
                maxAbs = Math.max(maxAbs, Math.abs(v));
            }
            if (maxAbs == 0f) return false;
            int slot = slots.size();
            asegurarCapacidad(slot + 1);
            float escala = maxAbs / RANGO_INT8;
            double norma2 = 0.0;
            int base = slot * dim;
            for (int i = 0; i < dim; i++) {
                int q = Math.round(buffer[i] / escala);
                datos[base + i] = (byte) q;
                norma2 += (double) q * q;
            }
            normasInversas[slot] = (float) (1.0 / Math.sqrt(norma2));
            slots.put(imageUrl, slot);
            return true;
        }

        private void asegurarCapacidad(int necesarios) {
            if (necesarios <= normasInversas.length) return;
            int nueva = normasInversas.length * 2;
            normasInversas = Arrays.copyOf(normasInversas, nueva);
            datos = Arrays.copyOf(datos, dim * nueva);
        }

        public ImageEmbeddingIndex construir() {
            int n = slots.size();
            if (n == 0) return VACIO;
            ImageEmbeddingIndex sinCalibrar = new ImageEmbeddingIndex(dim, Arrays.copyOf(datos, n * dim),
                    Arrays.copyOf(normasInversas, n), Map.copyOf(slots), 0.0, 0.0);
            return sinCalibrar.calibrado();
        }
    }

    private ImageEmbeddingIndex calibrado() {
        int n = normasInversas.length;
        if (n < 2) return this;
        Random azar = new Random(SEMILLA_CALIBRACION);
        double suma = 0.0;
        double sumaCuadrados = 0.0;
        for (int i = 0; i < PARES_CALIBRACION; i++) {
            int a = azar.nextInt(n);
            int b = azar.nextInt(n - 1);
            if (b >= a) b++;
            double c = coseno(a, b);
            suma += c;
            sumaCuadrados += c * c;
        }
        double m = suma / PARES_CALIBRACION;
        double varianza = Math.max(0.0, sumaCuadrados / PARES_CALIBRACION - m * m);
        return new ImageEmbeddingIndex(dim, datos, normasInversas, slots, m, Math.sqrt(varianza));
    }

    public int slot(String imageUrl) {
        if (imageUrl == null) return -1;
        Integer slot = slots.get(imageUrl);
        return slot == null ? -1 : slot;
    }

    public int dimension() {
        return dim;
    }

    public int size() {
        return normasInversas.length;
    }

    public boolean vacio() {
        return normasInversas.length == 0;
    }

    public boolean habilitado() {
        return normasInversas.length >= 2 && desvio > SIGMA_MINIMA;
    }

    public double media() {
        return media;
    }

    public double desvio() {
        return desvio;
    }

    public float[] vector(int slot) {
        float[] v = new float[dim];
        float factor = normasInversas[slot];
        int base = slot * dim;
        for (int i = 0; i < dim; i++) v[i] = datos[base + i] * factor;
        return v;
    }

    public void acumular(float[] destino, int slot, double peso) {
        float factor = (float) (peso * normasInversas[slot]);
        int base = slot * dim;
        for (int i = 0; i < dim; i++) destino[i] += datos[base + i] * factor;
    }

    public double coseno(int slotA, int slotB) {
        int baseA = slotA * dim;
        int baseB = slotB * dim;
        int dot = 0;
        for (int i = 0; i < dim; i++) dot += datos[baseA + i] * datos[baseB + i];
        return (double) dot * normasInversas[slotA] * normasInversas[slotB];
    }

    public Consulta consulta(float[] q) {
        float maxAbs = 0f;
        for (float v : q) maxAbs = Math.max(maxAbs, Math.abs(v));
        byte[] cuantizado = new byte[q.length];
        if (maxAbs == 0f) return new Consulta(cuantizado, 0.0);
        float escala = maxAbs / RANGO_INT8;
        double norma2 = 0.0;
        for (int i = 0; i < q.length; i++) {
            int c = Math.round(q[i] / escala);
            cuantizado[i] = (byte) c;
            norma2 += (double) c * c;
        }
        return new Consulta(cuantizado, 1.0 / Math.sqrt(norma2));
    }

    public record Consulta(byte[] valores, double normaInversa) {}

    public double coseno(Consulta consulta, int slot) {
        byte[] q = consulta.valores();
        int base = slot * dim;
        int dot = 0;
        for (int i = 0; i < dim; i++) dot += q[i] * datos[base + i];
        return (double) dot * normasInversas[slot] * consulta.normaInversa();
    }
}

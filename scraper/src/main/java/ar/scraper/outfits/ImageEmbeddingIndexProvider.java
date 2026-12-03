package ar.scraper.outfits;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

public class ImageEmbeddingIndexProvider {

    public static final String VERSION_MODELO = "marqo-fashionSigLIP-v1";

    private static final Logger LOG = LoggerFactory.getLogger(ImageEmbeddingIndexProvider.class);

    private record Estado(Object catalogo, ImageEmbeddingIndex indice) {}

    private final ImageEmbeddingPort puerto;
    private final Supplier<?> catalogoActual;
    private final ImageEmbeddingIndex fijo;
    private final AtomicBoolean cargando = new AtomicBoolean();
    private volatile Estado estado;

    public ImageEmbeddingIndexProvider(ImageEmbeddingPort puerto, Supplier<?> catalogoActual) {
        this.puerto = puerto;
        this.catalogoActual = catalogoActual;
        this.fijo = null;
    }

    private ImageEmbeddingIndexProvider(ImageEmbeddingIndex fijo) {
        this.puerto = null;
        this.catalogoActual = null;
        this.fijo = fijo;
    }

    public static ImageEmbeddingIndexProvider fijo(ImageEmbeddingIndex indice) {
        return new ImageEmbeddingIndexProvider(indice);
    }

    public static ImageEmbeddingIndexProvider vacio() {
        return fijo(ImageEmbeddingIndex.sinDatos());
    }

    public ImageEmbeddingIndex actual() {
        if (fijo != null) return fijo;
        Object catalogo = catalogoActual.get();
        Estado vigente = estado;
        if (vigente != null && vigente.catalogo() == catalogo) return vigente.indice();
        if (!cargando.compareAndSet(false, true)) {
            return vigente == null ? ImageEmbeddingIndex.sinDatos() : vigente.indice();
        }
        try {
            ImageEmbeddingIndex nuevo = cargar();
            estado = new Estado(catalogo, nuevo);
            return nuevo;
        } finally {
            cargando.set(false);
        }
    }

    private ImageEmbeddingIndex cargar() {
        long inicio = System.nanoTime();
        try {
            ImageEmbeddingIndex.Builder builder = ImageEmbeddingIndex.builder();
            puerto.leerIndumentariaActiva(VERSION_MODELO, builder::agregar);
            ImageEmbeddingIndex indice = builder.construir();
            LOG.info("[Embeddings] indice cargado: {} vectores, dim {}, {} ms", indice.size(), indice.dimension(),
                    (System.nanoTime() - inicio) / 1_000_000);
            return indice;
        } catch (RuntimeException e) {
            LOG.warn("[Embeddings] no se pudo cargar el indice, la similitud visual queda apagada: {}",
                    e.getMessage());
            return ImageEmbeddingIndex.sinDatos();
        }
    }
}

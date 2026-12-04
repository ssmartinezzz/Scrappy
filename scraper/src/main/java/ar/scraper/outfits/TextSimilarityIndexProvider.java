package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

public class TextSimilarityIndexProvider {

    private static final Logger LOG = LoggerFactory.getLogger(TextSimilarityIndexProvider.class);

    private record Estado(Object catalogo, TextSimilarityIndex indice) {}

    private final Executor ejecutor;
    private final TextSimilarityIndex fijo;
    private final AtomicBoolean construyendo = new AtomicBoolean();
    private volatile Estado estado;

    public TextSimilarityIndexProvider() {
        this(HiloDeFondo.ejecutor("texto-indice"));
    }

    public TextSimilarityIndexProvider(Executor ejecutor) {
        this.ejecutor = ejecutor;
        this.fijo = null;
    }

    private TextSimilarityIndexProvider(TextSimilarityIndex fijo) {
        this.ejecutor = null;
        this.fijo = fijo;
    }

    public static TextSimilarityIndexProvider fijo(TextSimilarityIndex indice) {
        return new TextSimilarityIndexProvider(indice);
    }

    public static TextSimilarityIndexProvider vacio() {
        return fijo(TextSimilarityIndex.sinDatos());
    }

    public TextSimilarityIndex actual(List<Product> catalogo) {
        if (fijo != null) return fijo;
        Estado vigente = estado;
        if (vigente != null && vigente.catalogo() == catalogo) return vigente.indice();
        if (construyendo.compareAndSet(false, true)) lanzar(catalogo);
        return vigente == null ? TextSimilarityIndex.sinDatos() : vigente.indice();
    }

    private void lanzar(List<Product> catalogo) {
        try {
            ejecutor.execute(() -> construir(catalogo));
        } catch (RuntimeException e) {
            construyendo.set(false);
            throw e;
        }
    }

    private void construir(List<Product> catalogo) {
        long inicio = System.nanoTime();
        try {
            TextSimilarityIndex indice = new TextSimilarityIndex(catalogo);
            estado = new Estado(catalogo, indice);
            LOG.info("[Texto] indice construido: {} productos, {} ms", indice.tamanio(),
                    (System.nanoTime() - inicio) / 1_000_000);
        } catch (RuntimeException e) {
            estado = new Estado(catalogo, TextSimilarityIndex.sinDatos());
            LOG.warn("[Texto] no se pudo construir el indice, la fuente de texto queda apagada: {}", e.getMessage());
        } finally {
            construyendo.set(false);
        }
    }
}

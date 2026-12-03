package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

public class BaseTendenciaProvider {

    private static final Logger LOG = LoggerFactory.getLogger(BaseTendenciaProvider.class);

    private record Estado(WeakReference<List<Product>> catalogo, CandidateSources.BaseTendencia base) {}

    private final Executor ejecutor;
    private final AtomicBoolean construyendo = new AtomicBoolean();
    private volatile Estado estado;

    public BaseTendenciaProvider() {
        this(HiloDeFondo.ejecutor("base-tendencia"));
    }

    public BaseTendenciaProvider(Executor ejecutor) {
        this.ejecutor = ejecutor;
    }

    public static BaseTendenciaProvider deshabilitado() {
        return new BaseTendenciaProvider(null);
    }

    public CandidateSources.BaseTendencia precalentada(List<Product> catalogo,
            Function<List<Product>, CandidateSources.BaseTendencia> calculo) {
        if (ejecutor == null) return null;
        Estado vigente = estado;
        if (vigente != null && vigente.catalogo().get() == catalogo) return vigente.base();
        if (construyendo.compareAndSet(false, true)) lanzar(catalogo, calculo);
        return null;
    }

    private void lanzar(List<Product> catalogo, Function<List<Product>, CandidateSources.BaseTendencia> calculo) {
        try {
            ejecutor.execute(() -> construir(catalogo, calculo));
        } catch (RuntimeException e) {
            construyendo.set(false);
            throw e;
        }
    }

    private void construir(List<Product> catalogo,
            Function<List<Product>, CandidateSources.BaseTendencia> calculo) {
        long inicio = System.nanoTime();
        try {
            estado = new Estado(new WeakReference<>(catalogo), calculo.apply(catalogo));
            LOG.info("[Base] tendencia precalculada: {} ms", (System.nanoTime() - inicio) / 1_000_000);
        } catch (RuntimeException e) {
            LOG.warn("[Base] no se pudo precalcular la tendencia, cada request la calcula: {}", e.getMessage());
        } finally {
            construyendo.set(false);
        }
    }
}

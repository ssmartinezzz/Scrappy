package ar.scraper.web;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

final class ParadaDeCorrida {

    private final AtomicBoolean detenida = new AtomicBoolean(false);

    void rearmar() {
        detenida.set(false);
    }

    boolean detenida() {
        return detenida.get();
    }

    void detener(Throwable causa, ExecutorService pool, Runnable cerrarNavegadores) {
        detenida.set(true);
        if (pool != null) {
            try {
                pool.shutdownNow();
            } catch (Throwable t) {
                causa.addSuppressed(t);
            }
        }
        try {
            cerrarNavegadores.run();
        } catch (Throwable t) {
            causa.addSuppressed(t);
        }
    }
}

package ar.scraper.outfits;

import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class HiloDeFondo {

    private static final long SEGUNDOS_OCIOSO = 60L;

    private HiloDeFondo() {}

    static Executor ejecutor(String nombre) {
        ThreadPoolExecutor ejecutor = new ThreadPoolExecutor(1, 1, SEGUNDOS_OCIOSO, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(), tarea -> {
                    Thread hilo = new Thread(tarea, nombre);
                    hilo.setDaemon(true);
                    return hilo;
                });
        ejecutor.allowCoreThreadTimeOut(true);
        return ejecutor;
    }
}

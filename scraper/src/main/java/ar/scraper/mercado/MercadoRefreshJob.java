package ar.scraper.mercado;

import lombok.RequiredArgsConstructor;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

@RequiredArgsConstructor
public class MercadoRefreshJob {

    private final MercadoService service;
    private final Duration silencio;

    private final AtomicLong generacion = new AtomicLong();
    private volatile boolean arrancado;

    public void alArrancar() {
        arrancado = true;
        Thread.ofVirtual().start(service::refrescar);
    }

    public void alCambiarElCatalogo() {
        if (!arrancado) return;
        long mia = generacion.incrementAndGet();
        Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(silencio);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (generacion.get() == mia) service.refrescar();
        });
    }
}

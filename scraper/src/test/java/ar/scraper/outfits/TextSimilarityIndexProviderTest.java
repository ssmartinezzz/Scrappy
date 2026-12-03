package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TextSimilarityIndexProvider")
class TextSimilarityIndexProviderTest {

    private static final class Cola implements Executor {
        private final Deque<Runnable> tareas = new ArrayDeque<>();

        @Override
        public void execute(Runnable tarea) {
            tareas.add(tarea);
        }

        int pendientes() {
            return tareas.size();
        }

        void correr() {
            while (!tareas.isEmpty()) tareas.poll().run();
        }
    }

    private static List<Product> catalogo(String prefijo, int n) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lista.add(Product.builder().sitio("S").nombre("Remera " + prefijo + i).precio(1000)
                    .url("https://t/" + prefijo + i).categoria("Remera").talles(List.of()).build());
        }
        return lista;
    }

    @Test
    @DisplayName("the first call serves an empty index, schedules the build and never builds on the caller thread")
    void firstCallIsEmptyAndAsync() {
        var cola = new Cola();
        var provider = new TextSimilarityIndexProvider(cola);
        var catalogo = catalogo("a", 5);

        assertThat(provider.actual(catalogo).tamanio()).isZero();
        assertThat(cola.pendientes()).isEqualTo(1);

        cola.correr();

        assertThat(provider.actual(catalogo).tamanio()).isEqualTo(5);
        assertThat(cola.pendientes()).isZero();
    }

    @Test
    @DisplayName("only one build is scheduled while another is in flight")
    void oneBuildAtATime() {
        var cola = new Cola();
        var provider = new TextSimilarityIndexProvider(cola);
        var catalogo = catalogo("a", 3);

        provider.actual(catalogo);
        provider.actual(catalogo);
        provider.actual(catalogo);

        assertThat(cola.pendientes()).isEqualTo(1);
    }

    @Test
    @DisplayName("a new catalog identity serves the previous index while the new one builds")
    void oldIndexServedWhileRebuilding() {
        var cola = new Cola();
        var provider = new TextSimilarityIndexProvider(cola);
        var primero = catalogo("a", 4);
        var segundo = catalogo("b", 7);
        provider.actual(primero);
        cola.correr();
        var viejo = provider.actual(primero);

        assertThat(provider.actual(segundo)).isSameAs(viejo);
        assertThat(cola.pendientes()).isEqualTo(1);

        cola.correr();

        assertThat(provider.actual(segundo).tamanio()).isEqualTo(7);
        assertThat(provider.actual(segundo)).isSameAs(provider.actual(segundo));
    }

    @Test
    @DisplayName("an equal but distinct list is a different catalog")
    void identityNotEquality() {
        var cola = new Cola();
        var provider = new TextSimilarityIndexProvider(cola);
        var primero = catalogo("a", 4);
        provider.actual(primero);
        cola.correr();

        provider.actual(new ArrayList<>(primero));

        assertThat(cola.pendientes()).isEqualTo(1);
    }

    @Test
    @DisplayName("a failed build leaves an empty index for that catalog and is not retried on every request")
    void failureServesEmptyIndex() {
        var cola = new Cola();
        var provider = new TextSimilarityIndexProvider(cola);
        List<Product> roto = new ArrayList<>();
        roto.add(null);

        provider.actual(roto);
        cola.correr();

        assertThat(provider.actual(roto).tamanio()).isZero();
        assertThat(cola.pendientes()).isZero();
    }

    @Test
    @DisplayName("a rejected submission releases the build slot")
    void rejectedSubmissionReleasesSlot() {
        var intentos = new AtomicInteger();
        Executor rechaza = tarea -> {
            if (intentos.incrementAndGet() == 1) throw new java.util.concurrent.RejectedExecutionException("lleno");
        };
        var provider = new TextSimilarityIndexProvider(rechaza);
        var catalogo = catalogo("a", 2);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> provider.actual(catalogo))
                .isInstanceOf(java.util.concurrent.RejectedExecutionException.class);
        provider.actual(catalogo);

        assertThat(intentos.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("fijo serves the given index and vacio an empty one, whatever the catalog")
    void fixedAndEmpty() {
        var indice = new TextSimilarityIndex(catalogo("a", 3));

        assertThat(TextSimilarityIndexProvider.fijo(indice).actual(catalogo("z", 1))).isSameAs(indice);
        assertThat(TextSimilarityIndexProvider.vacio().actual(catalogo("z", 1)).tamanio()).isZero();
    }

    @Test
    @DisplayName("the default provider builds on a background thread, not on the caller")
    void defaultBuildsOffTheCallerThread() throws Exception {
        var provider = new TextSimilarityIndexProvider();
        var catalogo = catalogo("a", 50);

        assertThat(provider.actual(catalogo).tamanio()).isZero();
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (provider.actual(catalogo).tamanio() == 0 && System.nanoTime() < limite) {
            Thread.sleep(10);
        }

        assertThat(provider.actual(catalogo).tamanio()).isEqualTo(50);
    }

    @Test
    @DisplayName("concurrent callers trigger a single build")
    void concurrentCallersSingleBuild() throws Exception {
        var construcciones = new AtomicInteger();
        var arranque = new CountDownLatch(1);
        Executor contador = tarea -> {
            construcciones.incrementAndGet();
            tarea.run();
        };
        var provider = new TextSimilarityIndexProvider(contador);
        var catalogo = catalogo("a", 200);
        ExecutorService hilos = Executors.newFixedThreadPool(8);
        try {
            for (int i = 0; i < 8; i++) {
                hilos.submit(() -> {
                    arranque.await();
                    provider.actual(catalogo);
                    return null;
                });
            }
            arranque.countDown();
        } finally {
            hilos.shutdown();
            hilos.awaitTermination(10, TimeUnit.SECONDS);
        }

        assertThat(construcciones.get()).isEqualTo(1);
        assertThat(provider.actual(catalogo).tamanio()).isEqualTo(200);
    }
}

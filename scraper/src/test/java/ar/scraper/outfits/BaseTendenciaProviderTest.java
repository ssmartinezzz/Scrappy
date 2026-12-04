package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BaseTendenciaProvider")
class BaseTendenciaProviderTest {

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

    private final CandidateSources fuentes = new CandidateSources(new RecommendationService());

    private static List<Product> catalogo(int n) {
        List<Product> lista = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int scoreP = (i * 37) % 100;
            lista.add(Product.builder().sitio("S").nombre("Item " + i).precio(1000).url("https://t/" + i)
                    .categoria("C" + i % 4).talles(List.of())
                    .ml(new Product.MlScore(scoreP, List.of(), false, "estable", scoreP, 0.0, "standard")).build());
        }
        return lista;
    }

    private CandidateSources.BaseTendencia calcular(List<Product> productos) {
        return fuentes.baseTendencia(productos, true);
    }

    @Test
    @DisplayName("the first call returns nothing, schedules the build off-thread, and the next call serves it")
    void buildsAsync() {
        var cola = new Cola();
        var provider = new BaseTendenciaProvider(cola);
        var productos = catalogo(1200);

        assertThat(provider.precalentada(productos, this::calcular)).isNull();
        assertThat(cola.pendientes()).isEqualTo(1);
        cola.correr();

        var base = provider.precalentada(productos, this::calcular);
        assertThat(base).isNotNull();
        assertThat(base.ordenados()).containsExactlyElementsOf(calcular(productos).ordenados());
        assertThat(base.completa()).isEqualTo(calcular(productos).completa());
        assertThat(cola.pendientes()).isZero();
    }

    @Test
    @DisplayName("only one build is scheduled while one is in flight")
    void oneBuildAtATime() {
        var cola = new Cola();
        var provider = new BaseTendenciaProvider(cola);
        var productos = catalogo(10);

        provider.precalentada(productos, this::calcular);
        provider.precalentada(productos, this::calcular);

        assertThat(cola.pendientes()).isEqualTo(1);
    }

    @Test
    @DisplayName("a new catalog identity is never served the old base and triggers a rebuild")
    void newCatalogRebuilds() {
        var cola = new Cola();
        var provider = new BaseTendenciaProvider(cola);
        var primero = catalogo(10);
        var segundo = catalogo(20);
        provider.precalentada(primero, this::calcular);
        cola.correr();

        assertThat(provider.precalentada(segundo, this::calcular)).isNull();
        assertThat(cola.pendientes()).isEqualTo(1);
        cola.correr();

        assertThat(provider.precalentada(segundo, this::calcular).ordenados()).hasSize(20);
    }

    @Test
    @DisplayName("a failed build leaves nothing served and releases the slot")
    void failureReleasesSlot() {
        var cola = new Cola();
        var provider = new BaseTendenciaProvider(cola);
        var productos = catalogo(5);
        provider.precalentada(productos, p -> {
            throw new IllegalStateException("roto");
        });
        cola.correr();

        assertThat(provider.precalentada(productos, this::calcular)).isNull();
        assertThat(cola.pendientes()).isEqualTo(1);
    }

    @Test
    @DisplayName("a rejected submission releases the slot")
    void rejectedReleasesSlot() {
        var intentos = new AtomicInteger();
        Executor rechaza = tarea -> {
            if (intentos.incrementAndGet() == 1) throw new RejectedExecutionException("lleno");
        };
        var provider = new BaseTendenciaProvider(rechaza);
        var productos = catalogo(5);

        assertThatThrownBy(() -> provider.precalentada(productos, this::calcular))
                .isInstanceOf(RejectedExecutionException.class);
        provider.precalentada(productos, this::calcular);

        assertThat(intentos.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("a disabled provider never builds")
    void disabled() {
        assertThat(BaseTendenciaProvider.deshabilitado().precalentada(catalogo(5), this::calcular)).isNull();
    }
}

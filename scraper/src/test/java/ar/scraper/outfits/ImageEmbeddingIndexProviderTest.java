package ar.scraper.outfits;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("ImageEmbeddingIndexProvider")
class ImageEmbeddingIndexProviderTest {

    private static void sembrar(ImageEmbeddingPort puerto, String... urls) {
        doAnswer(inv -> {
            ImageEmbeddingPort.Fila fila = inv.getArgument(1);
            for (int i = 0; i < urls.length; i++) {
                float[] v = new float[4];
                v[i % 4] = 1f;
                fila.aceptar(urls[i], 4, ImageEmbeddingIndexTestSupport.blob(v));
            }
            return null;
        }).when(puerto).leerIndumentariaActiva(eq(ImageEmbeddingIndexProvider.VERSION_MODELO), any());
    }

    @Test
    @DisplayName("loads lazily once and reuses the index while the catalog object is the same")
    void loadsOnceForTheSameCatalog() {
        ImageEmbeddingPort puerto = mock(ImageEmbeddingPort.class);
        sembrar(puerto, "a", "b");
        Object catalogo = new Object();
        var provider = new ImageEmbeddingIndexProvider(puerto, () -> catalogo);

        verify(puerto, times(0)).leerIndumentariaActiva(any(), any());
        var primero = provider.actual();
        var segundo = provider.actual();

        assertThat(primero.size()).isEqualTo(2);
        assertThat(segundo).isSameAs(primero);
        verify(puerto, times(1)).leerIndumentariaActiva(any(), any());
    }

    @Test
    @DisplayName("reloads when the served catalog object changes")
    void reloadsOnCatalogChange() {
        ImageEmbeddingPort puerto = mock(ImageEmbeddingPort.class);
        sembrar(puerto, "a", "b");
        AtomicReference<Object> catalogo = new AtomicReference<>(new Object());
        var provider = new ImageEmbeddingIndexProvider(puerto, catalogo::get);

        var primero = provider.actual();
        sembrar(puerto, "a", "b", "c");
        catalogo.set(new Object());
        var segundo = provider.actual();

        assertThat(segundo).isNotSameAs(primero);
        assertThat(segundo.size()).isEqualTo(3);
        verify(puerto, times(2)).leerIndumentariaActiva(any(), any());
    }

    @Test
    @DisplayName("a failing load serves an empty index and retries only on the next catalog change")
    void failureIsEmptyAndRetriedOnChange() {
        ImageEmbeddingPort puerto = mock(ImageEmbeddingPort.class);
        doThrow(new IllegalStateException("db caida")).when(puerto).leerIndumentariaActiva(any(), any());
        AtomicReference<Object> catalogo = new AtomicReference<>(new Object());
        var provider = new ImageEmbeddingIndexProvider(puerto, catalogo::get);

        assertThat(provider.actual().vacio()).isTrue();
        assertThat(provider.actual().vacio()).isTrue();
        verify(puerto, times(1)).leerIndumentariaActiva(any(), any());

        sembrar(puerto, "a", "b");
        catalogo.set(new Object());
        assertThat(provider.actual().size()).isEqualTo(2);
    }

    @Test
    @DisplayName("a request that arrives while a load is running does not wait for it")
    void concurrentCallerDoesNotBlock() {
        ImageEmbeddingPort puerto = mock(ImageEmbeddingPort.class);
        Object catalogo = new Object();
        AtomicReference<ImageEmbeddingIndexProvider> ref = new AtomicReference<>();
        AtomicReference<ImageEmbeddingIndex> durante = new AtomicReference<>();
        doAnswer(inv -> {
            durante.set(ref.get().actual());
            return null;
        }).when(puerto).leerIndumentariaActiva(any(), any());
        ref.set(new ImageEmbeddingIndexProvider(puerto, () -> catalogo));

        ref.get().actual();

        assertThat(durante.get().vacio()).isTrue();
        verify(puerto, times(1)).leerIndumentariaActiva(any(), any());
    }

    @Test
    @DisplayName("the fixed and empty providers never touch a port")
    void fixedProviders() {
        var indice = ImageEmbeddingIndex.builder().construir();

        assertThat(ImageEmbeddingIndexProvider.fijo(indice).actual()).isSameAs(indice);
        assertThat(ImageEmbeddingIndexProvider.vacio().actual().vacio()).isTrue();
    }
}

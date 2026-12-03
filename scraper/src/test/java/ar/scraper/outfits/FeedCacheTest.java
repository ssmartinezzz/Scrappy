package ar.scraper.outfits;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeedCache")
class FeedCacheTest {

    private static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BETO = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private final Object catalogo = new Object();

    private static FeedCache.Clave clave(UUID usuario, String categoria) {
        return new FeedCache.Clave(usuario, 1L, 7, 9, categoria, "");
    }

    private static FeedCache.Entrada entrada() {
        return new FeedCache.Entrada(new FeedReranker.Ranking(List.of(), 0), 0, 0);
    }

    @Test
    @DisplayName("stores and returns an entry for the same key and catalog")
    void hit() {
        var cache = new FeedCache(4);
        var e = entrada();
        cache.guardar(clave(ANA, ""), catalogo, e, cache.marca());

        assertThat(cache.buscar(clave(ANA, ""), catalogo)).isSameAs(e);
    }

    @Test
    @DisplayName("every key component isolates")
    void keyIsolation() {
        var cache = new FeedCache(16);
        cache.guardar(clave(ANA, ""), catalogo, entrada(), cache.marca());

        assertThat(cache.buscar(clave(BETO, ""), catalogo)).isNull();
        assertThat(cache.buscar(clave(ANA, "remera"), catalogo)).isNull();
        assertThat(cache.buscar(new FeedCache.Clave(ANA, 2L, 7, 9, "", ""), catalogo)).isNull();
        assertThat(cache.buscar(new FeedCache.Clave(ANA, 1L, 8, 9, "", ""), catalogo)).isNull();
        assertThat(cache.buscar(new FeedCache.Clave(ANA, 1L, 7, 10, "", ""), catalogo)).isNull();
        assertThat(cache.buscar(new FeedCache.Clave(ANA, 1L, 7, 9, "", "hombre"), catalogo)).isNull();
    }

    @Test
    @DisplayName("a different catalog object misses even when the identity hash collides, and drops the entry")
    void catalogMismatchMisses() {
        var cache = new FeedCache(4);
        cache.guardar(clave(ANA, ""), catalogo, entrada(), cache.marca());

        assertThat(cache.buscar(clave(ANA, ""), new Object())).isNull();
        assertThat(cache.tamanio()).isZero();
    }

    @Test
    @DisplayName("evicts the least recently used entry past the bound")
    void lruBound() {
        var cache = new FeedCache(2);
        cache.guardar(clave(ANA, "a"), catalogo, entrada(), cache.marca());
        cache.guardar(clave(ANA, "b"), catalogo, entrada(), cache.marca());
        cache.buscar(clave(ANA, "a"), catalogo);
        cache.guardar(clave(ANA, "c"), catalogo, entrada(), cache.marca());

        assertThat(cache.tamanio()).isEqualTo(2);
        assertThat(cache.buscar(clave(ANA, "b"), catalogo)).isNull();
        assertThat(cache.buscar(clave(ANA, "a"), catalogo)).isNotNull();
        assertThat(cache.buscar(clave(ANA, "c"), catalogo)).isNotNull();
    }

    @Test
    @DisplayName("invalidating a user drops all of their entries and none of anyone else's")
    void invalidatesOnlyThatUser() {
        var cache = new FeedCache(8);
        cache.guardar(clave(ANA, "a"), catalogo, entrada(), cache.marca());
        cache.guardar(clave(ANA, "b"), catalogo, entrada(), cache.marca());
        cache.guardar(clave(BETO, "a"), catalogo, entrada(), cache.marca());

        cache.invalidar(ANA);

        assertThat(cache.buscar(clave(ANA, "a"), catalogo)).isNull();
        assertThat(cache.buscar(clave(ANA, "b"), catalogo)).isNull();
        assertThat(cache.buscar(clave(BETO, "a"), catalogo)).isNotNull();
    }

    @Test
    @DisplayName("a value computed before an invalidation is not stored after it")
    void staleWriteIsDropped() {
        var cache = new FeedCache(8);
        long marca = cache.marca();

        cache.invalidar(ANA);
        cache.guardar(clave(ANA, ""), catalogo, entrada(), marca);

        assertThat(cache.buscar(clave(ANA, ""), catalogo)).isNull();
    }

    @Test
    @DisplayName("a disabled cache never stores")
    void disabled() {
        var cache = FeedCache.deshabilitada();
        cache.guardar(clave(ANA, ""), catalogo, entrada(), cache.marca());

        assertThat(cache.habilitada()).isFalse();
        assertThat(cache.buscar(clave(ANA, ""), catalogo)).isNull();
        assertThat(cache.tamanio()).isZero();
    }
}

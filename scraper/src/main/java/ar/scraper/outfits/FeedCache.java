package ar.scraper.outfits;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public final class FeedCache {

    public static final int CAPACIDAD_POR_DEFECTO = 512;
    public static final int PROFUNDIDAD = 240;

    public record Clave(UUID usuario, long dia, int catalogo, int indiceTexto, String categoria, String genero) {}

    public record Entrada(FeedReranker.Ranking ranking, int universo, int profundidad) {}

    private final CatalogoLru<Clave, Entrada> entradas;
    private final AtomicLong invalidaciones = new AtomicLong();

    public FeedCache(int capacidad) {
        this.entradas = new CatalogoLru<>(capacidad);
    }

    public static FeedCache deshabilitada() {
        return new FeedCache(0);
    }

    public boolean habilitada() {
        return entradas.habilitado();
    }

    public Entrada buscar(Clave clave, Object catalogo) {
        return entradas.buscar(clave, catalogo);
    }

    public long marca() {
        return invalidaciones.get();
    }

    public void guardar(Clave clave, Object catalogo, Entrada entrada, long marca) {
        if (invalidaciones.get() == marca) entradas.guardar(clave, catalogo, entrada);
    }

    public void invalidar(UUID usuario) {
        invalidaciones.incrementAndGet();
        entradas.quitarSi(clave -> clave.usuario().equals(usuario));
    }

    public int tamanio() {
        return entradas.tamanio();
    }
}

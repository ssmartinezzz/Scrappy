package ar.scraper.outfits;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class CatalogoLru<K, V> {

    private record Anclado<V>(WeakReference<Object> catalogo, V valor) {}

    private final int capacidad;
    private final Map<K, Anclado<V>> mapa;

    public CatalogoLru(int capacidad) {
        this.capacidad = Math.max(0, capacidad);
        this.mapa = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Anclado<V>> masViejo) {
                return size() > CatalogoLru.this.capacidad;
            }
        };
    }

    public boolean habilitado() {
        return capacidad > 0;
    }

    public synchronized V buscar(K clave, Object catalogo) {
        Anclado<V> anclado = mapa.get(clave);
        if (anclado == null) return null;
        if (anclado.catalogo().get() != catalogo) {
            mapa.remove(clave);
            return null;
        }
        return anclado.valor();
    }

    public synchronized void guardar(K clave, Object catalogo, V valor) {
        if (capacidad == 0) return;
        mapa.put(clave, new Anclado<>(new WeakReference<>(catalogo), valor));
    }

    public synchronized void quitarSi(Predicate<K> criterio) {
        mapa.keySet().removeIf(criterio);
    }

    public synchronized int tamanio() {
        return mapa.size();
    }
}

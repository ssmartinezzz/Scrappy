package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

final class ExplorationSample {

    private static final long GOLDEN = 0x9E3779B97F4A7C15L;
    private static final long MEZCLA_1 = 0xBF58476D1CE4E5B9L;
    private static final long MEZCLA_2 = 0x94D049BB133111EBL;
    private static final Comparator<Sorteado> ORDEN = Comparator
            .comparingLong(Sorteado::prioridad)
            .thenComparing(Sorteado::clave);

    private record Sorteado(Product producto, long prioridad, String clave) {}

    private final long semilla;
    private final int capacidad;
    private final PriorityQueue<Sorteado> mejores;

    ExplorationSample(long semilla, int capacidad) {
        this.semilla = semilla;
        this.capacidad = capacidad;
        this.mejores = new PriorityQueue<>(capacidad + 1, ORDEN.reversed());
    }

    int capacidad() {
        return capacidad;
    }

    void ofrecer(Product p) {
        String clave = CandidateSources.clave(p);
        long prioridad = prioridad(semilla, clave);
        if (mejores.size() >= capacidad && prioridad > mejores.peek().prioridad()) return;
        Sorteado candidato = new Sorteado(p, prioridad, clave);
        if (mejores.size() < capacidad) {
            mejores.add(candidato);
        } else if (ORDEN.compare(candidato, mejores.peek()) < 0) {
            mejores.poll();
            mejores.add(candidato);
        }
    }

    List<Product> sin(Set<String> excluidas, int maximo) {
        Sorteado[] ordenados = mejores.toArray(new Sorteado[0]);
        Arrays.sort(ordenados, ORDEN);
        List<Product> lista = new ArrayList<>(Math.min(maximo, ordenados.length));
        for (Sorteado o : ordenados) {
            if (lista.size() == maximo) break;
            if (!excluidas.contains(o.clave())) lista.add(o.producto());
        }
        return lista;
    }

    static long prioridad(long semilla, String clave) {
        long z = semilla + clave.hashCode() * GOLDEN;
        z = (z ^ (z >>> 30)) * MEZCLA_1;
        z = (z ^ (z >>> 27)) * MEZCLA_2;
        return z ^ (z >>> 31);
    }
}

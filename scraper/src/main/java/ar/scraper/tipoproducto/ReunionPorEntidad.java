package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

final class ReunionPorEntidad {

    private record Entidad(String categoria, ClaveDeTipo clave) {

        static Entidad de(String identidad) {
            int corte = identidad.indexOf('/');
            return new Entidad(identidad.substring(0, corte), ClaveDeTipo.parsear(identidad.substring(corte + 1)));
        }

        boolean compatible(Entidad otra) {
            return equals(otra) || categoria.equals(otra.categoria)
                    && clave.compatible(otra.clave, PalabrasDeVariante.de(categoria));
        }
    }

    private record Candidato(int grupo, long sitios, int ofertas, int tamanio, String primeraUrl) {
    }

    private static final Comparator<Candidato> MAYORIA = Comparator.comparingLong(Candidato::sitios)
            .thenComparingInt(Candidato::ofertas)
            .thenComparingInt(Candidato::tamanio)
            .thenComparing(Candidato::primeraUrl, Comparator.reverseOrder());

    private final List<List<Product>> grupos = new ArrayList<>();
    private final Map<String, Entidad> entidades = new HashMap<>();
    private final Map<String, TreeSet<Integer>> gruposPorIdentidad = new TreeMap<>();

    private ReunionPorEntidad(List<List<Product>> originales) {
        for (List<Product> grupo : originales) {
            int indice = grupos.size();
            grupos.add(new ArrayList<>(grupo));
            for (Product p : grupo) anotar(p, indice);
        }
    }

    static List<List<Product>> reunir(List<List<Product>> grupos) {
        ReunionPorEntidad reunion = new ReunionPorEntidad(grupos);
        for (String identidad : reunion.gruposPorIdentidad.keySet()) reunion.reunir(identidad);
        reunion.grupos.removeIf(List::isEmpty);
        return reunion.grupos;
    }

    private void anotar(Product p, int indice) {
        if (p.tipo() == null) return;
        entidades.computeIfAbsent(p.tipo().identidad(), Entidad::de);
        gruposPorIdentidad.computeIfAbsent(p.tipo().identidad(), k -> new TreeSet<>()).add(indice);
    }

    private void reunir(String identidad) {
        List<Integer> origenes = List.copyOf(gruposPorIdentidad.get(identidad));
        if (origenes.size() < 2) return;
        elegir(identidad, origenes).ifPresent(destino -> {
            for (int origen : origenes) {
                if (origen != destino) mudar(identidad, origen, destino);
            }
        });
    }

    private Optional<Integer> elegir(String identidad, List<Integer> candidatos) {
        return candidatos.stream()
                .filter(i -> sinContradiccion(entidades.get(identidad), grupos.get(i)))
                .map(i -> candidato(identidad, i))
                .max(MAYORIA).map(Candidato::grupo);
    }

    private Candidato candidato(String identidad, int indice) {
        List<Product> ofertas = grupos.get(indice).stream().filter(p -> esDe(p, identidad)).toList();
        return new Candidato(indice, ofertas.stream().map(Product::sitio).distinct().count(), ofertas.size(),
                grupos.get(indice).size(), primeraUrl(ofertas));
    }

    private void mudar(String identidad, int origen, int destino) {
        Entidad entidad = entidades.get(identidad);
        List<Product> mudadas = new ArrayList<>();
        List<Product> quedan = new ArrayList<>();
        for (Product p : grupos.get(origen)) {
            boolean acompania = p.tipo() != null && entidad.compatible(entidades.get(p.tipo().identidad()))
                    && sinContradiccion(entidades.get(p.tipo().identidad()), grupos.get(destino));
            (esDe(p, identidad) || acompania ? mudadas : quedan).add(p);
        }
        grupos.set(origen, quedan);
        grupos.get(destino).addAll(mudadas);
        for (Product p : mudadas) {
            TreeSet<Integer> indices = gruposPorIdentidad.get(p.tipo().identidad());
            if (quedan.stream().noneMatch(q -> esDe(q, p.tipo().identidad()))) indices.remove(origen);
            indices.add(destino);
        }
    }

    private boolean sinContradiccion(Entidad entidad, List<Product> grupo) {
        return grupo.stream().filter(p -> p.tipo() != null)
                .allMatch(p -> entidad.compatible(entidades.get(p.tipo().identidad())));
    }

    private static boolean esDe(Product p, String identidad) {
        return p.tipo() != null && p.tipo().identidad().equals(identidad);
    }

    private static String primeraUrl(List<Product> ofertas) {
        return ofertas.stream().map(p -> p.url() == null ? "" : p.url()).min(Comparator.naturalOrder()).orElse("");
    }
}

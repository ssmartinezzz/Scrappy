package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

final class ReunionPorEntidad {

    private record Candidato(int grupo, long sitios, int ofertas, int tamanio, String primeraUrl) {
    }

    private static final Comparator<Candidato> MAYORIA = Comparator.comparingLong(Candidato::sitios)
            .thenComparingInt(Candidato::ofertas)
            .thenComparingInt(Candidato::tamanio)
            .thenComparing(Candidato::primeraUrl, Comparator.reverseOrder());

    private ReunionPorEntidad() {
    }

    static List<List<Product>> reunir(List<List<Product>> grupos) {
        Map<String, Map<Integer, List<Product>>> porEntidad = new TreeMap<>();
        for (int i = 0; i < grupos.size(); i++) {
            for (Product p : grupos.get(i)) {
                if (p.tipo() == null) continue;
                porEntidad.computeIfAbsent(p.tipo().identidad(), k -> new TreeMap<>())
                        .computeIfAbsent(i, k -> new ArrayList<>()).add(p);
            }
        }
        List<List<Product>> reunidos = new ArrayList<>(grupos.size());
        for (List<Product> grupo : grupos) reunidos.add(new ArrayList<>(grupo));
        for (Map.Entry<String, Map<Integer, List<Product>>> entidad : porEntidad.entrySet()) {
            Map<Integer, List<Product>> partes = entidad.getValue();
            if (partes.size() < 2) continue;
            elegir(entidad.getKey(), partes, grupos).ifPresent(destino -> mudar(partes, destino, reunidos));
        }
        reunidos.removeIf(List::isEmpty);
        return reunidos;
    }

    private static boolean contradice(String identidad, List<Product> grupo) {
        int corte = identidad.indexOf('/');
        Predicate<String> variante = PalabrasDeVariante.de(identidad.substring(0, corte));
        ClaveDeTipo clave = ClaveDeTipo.parsear(identidad.substring(corte + 1));
        return grupo.stream().filter(p -> p.tipo() != null && !p.tipo().identidad().equals(identidad))
                .map(p -> p.tipo().identidad())
                .anyMatch(otra -> !otra.startsWith(identidad.substring(0, corte + 1))
                        || !clave.compatible(ClaveDeTipo.parsear(otra.substring(corte + 1)), variante));
    }

    private static Optional<Integer> elegir(String identidad, Map<Integer, List<Product>> partes, List<List<Product>> grupos) {
        return partes.entrySet().stream()
                .filter(e -> !contradice(identidad, grupos.get(e.getKey())))
                .map(e -> new Candidato(e.getKey(), e.getValue().stream().map(Product::sitio).distinct().count(),
                        e.getValue().size(), grupos.get(e.getKey()).size(), primeraUrl(e.getValue())))
                .max(MAYORIA).map(Candidato::grupo);
    }

    private static void mudar(Map<Integer, List<Product>> partes, int destino, List<List<Product>> grupos) {
        partes.forEach((origen, ofertas) -> {
            if (origen == destino) return;
            grupos.get(origen).removeAll(ofertas);
            grupos.get(destino).addAll(ofertas);
        });
    }

    private static String primeraUrl(List<Product> ofertas) {
        return ofertas.stream().map(p -> p.url() == null ? "" : p.url()).min(Comparator.naturalOrder()).orElse("");
    }
}

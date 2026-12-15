package ar.scraper.tipoproducto;

import ar.scraper.model.AgrupadorDeOfertas;
import ar.scraper.model.Product;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

public class AgrupadorPorTipo implements AgrupadorDeOfertas {

    static final double MARGEN_DE_PRECIO = 0.10;

    private static final Comparator<Product> ORDEN_ESTABLE = Comparator
            .comparingDouble(Product::precio)
            .thenComparing(Product::sitio)
            .thenComparing(p -> p.url() == null ? "" : p.url());

    private final Set<String> categoriasSinTipo;

    public static final Set<String> CATEGORIAS_SIN_AGRUPACION = Set.of("Cooler", "Fuente", "Networking", "Joystick", "Gabinete", "Teclado",
            "Zapatilla", "Botines", "Borcego", "Proteína", "Proteína Isolada", "Proteína Vegetal",
            "Creatina", "BCAA", "Suplemento", "Vitaminas", "Magnesio", "Colágeno", "Pre-Workout", "Quemadores", "Gainer", "Barra Proteica",
            "Snack Proteico", "Pancake Proteico");

    public AgrupadorPorTipo() {
        this(CATEGORIAS_SIN_AGRUPACION);
    }

    public AgrupadorPorTipo(Set<String> categoriasSinTipo) {
        this.categoriasSinTipo = Set.copyOf(categoriasSinTipo);
    }

    private record Entidad(String categoria, ClaveDeTipo clave, List<Product> productos) {
        int riqueza() {
            return clave.riqueza();
        }
    }

    private static final class Cluster {
        ClaveDeTipo clave;
        final List<Product> productos = new ArrayList<>();
        final Map<String, List<Double>> preciosPorSitio = new HashMap<>();

        Cluster(Entidad e) {
            clave = e.clave();
            agregar(e);
        }

        void agregar(Entidad e) {
            productos.addAll(e.productos());
            for (Product p : e.productos()) {
                preciosPorSitio.computeIfAbsent(p.sitio(), k -> new ArrayList<>()).add(p.precio());
            }
        }

        boolean vetaPorTienda(Entidad e) {
            Map<String, List<Double>> nuevos = new HashMap<>();
            for (Product p : e.productos()) {
                nuevos.computeIfAbsent(p.sitio(), k -> new ArrayList<>()).add(p.precio());
            }
            for (Map.Entry<String, List<Double>> s : nuevos.entrySet()) {
                List<Double> propios = preciosPorSitio.get(s.getKey());
                if (propios == null) continue;
                boolean algunoCercano = propios.stream()
                        .anyMatch(x -> s.getValue().stream().anyMatch(y -> !distintoPrecio(x, y)));
                if (!algunoCercano) return true;
            }
            return false;
        }

        private static boolean distintoPrecio(double a, double b) {
            double mayor = Math.max(a, b);
            return mayor > 0 && Math.abs(a - b) / mayor > MARGEN_DE_PRECIO;
        }
    }

    @Override
    public Reparto repartir(List<Product> productos) {
        Map<String, List<Product>> porIdentidad = new TreeMap<>();
        List<Product> sinTipo = new ArrayList<>();
        for (Product p : productos) {
            if (p.tipo() == null || categoriasSinTipo.contains(categoriaDe(p))) {
                sinTipo.add(p);
            } else {
                porIdentidad.computeIfAbsent(p.tipo().identidad(), k -> new ArrayList<>()).add(p);
            }
        }
        Map<String, List<Entidad>> porBloque = new TreeMap<>();
        for (Map.Entry<String, List<Product>> e : porIdentidad.entrySet()) {
            String identidad = e.getKey();
            String categoria = identidad.substring(0, identidad.indexOf('/'));
            ClaveDeTipo clave = ClaveDeTipo.parsear(identidad.substring(identidad.indexOf('/') + 1));
            e.getValue().sort(ORDEN_ESTABLE);
            porBloque.computeIfAbsent(categoria + "/" + clave.marca(), k -> new ArrayList<>())
                    .add(new Entidad(categoria, clave, e.getValue()));
        }
        List<List<Product>> porTipo = new ArrayList<>();
        for (List<Entidad> bloque : porBloque.values()) {
            for (Cluster c : absorber(bloque)) {
                c.productos.sort(ORDEN_ESTABLE);
                porTipo.add(c.productos);
            }
        }
        return new Reparto(porTipo, sinTipo);
    }

    @Override
    public List<List<Product>> reunir(List<List<Product>> gruposPorNombre) {
        return ReunionPorEntidad.reunir(gruposPorNombre);
    }

    private static String categoriaDe(Product p) {
        String identidad = p.tipo().identidad();
        return identidad.substring(0, identidad.indexOf('/'));
    }

    private List<Cluster> absorber(List<Entidad> bloque) {
        List<Entidad> orden = new ArrayList<>(bloque);
        orden.sort(Comparator.comparingInt(Entidad::riqueza).reversed()
                .thenComparing(e -> e.clave().texto()));
        Predicate<String> variante = PalabrasDeVariante.de(orden.get(0).categoria());
        List<Cluster> clusters = new ArrayList<>();
        for (Entidad e : orden) {
            List<Cluster> candidatos = new ArrayList<>();
            for (Cluster c : clusters) {
                if (c.clave.compatible(e.clave(), variante)) candidatos.add(c);
            }
            if (candidatos.size() == 1 && !candidatos.get(0).vetaPorTienda(e)) {
                Cluster c = candidatos.get(0);
                c.clave = c.clave.fusionar(e.clave());
                c.agregar(e);
            } else {
                clusters.add(new Cluster(e));
            }
        }
        return clusters;
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class FeedReranker {

    public static final int VENTANA = 24;
    public static final int MAX_CATEGORIA = 4;
    public static final int MAX_MARCA = 3;
    public static final int MAX_SITIO = 6;
    public static final int CADA_EXPLORACION = 8;
    public static final int CADA_RESERVA = 6;

    static final int LOOKAHEAD = 200;

    private final RecommendationService servicio;
    private final CandidateSources fuentes;

    public FeedReranker(RecommendationService servicio) {
        this.servicio = servicio;
        this.fuentes = new CandidateSources(servicio);
    }

    public record Solicitud(List<Product> productos, Object identidadCatalogo,
                            OutfitService.FeedbackModel modelo, TasteProfile perfil, UUID sujeto, Instant ahora,
                            boolean topeCategoria, boolean empateAgrupado) {}

    public record Adicionales(TextSimilarityIndex texto, CandidateSources.BaseTendencia base) {
        public static final Adicionales NINGUNO = new Adicionales(null, null);
    }

    public record Ranking(List<Product> productos, int total) {}

    public CandidateSources.BaseTendencia baseTendencia(List<Product> productos, boolean empateAgrupado) {
        return fuentes.baseTendencia(productos, empateAgrupado);
    }

    public static int limite(int desde, int tamanio, int universo) {
        return (int) Math.min((long) Math.max(0, desde) + Math.max(0, tamanio), universo);
    }

    public RecommendationService.PaginaRankeada pagina(Solicitud s, int desde, int tamanio) {
        if (s.productos() == null) return new RecommendationService.PaginaRankeada(List.of(), 0);
        int limite = limite(desde, tamanio, s.productos().size());
        return recortar(rankear(s, Adicionales.NINGUNO, limite), desde, limite);
    }

    public static RecommendationService.PaginaRankeada recortar(Ranking ranking, int desde, int limite) {
        List<Product> salida = ranking.productos();
        int inicio = Math.min(Math.max(0, desde), salida.size());
        int fin = Math.min(limite, salida.size());
        return new RecommendationService.PaginaRankeada(new ArrayList<>(salida.subList(inicio, Math.max(inicio, fin))),
                ranking.total());
    }

    public Ranking rankear(Solicitud s, Adicionales extra, int limite) {
        TasteProfile base = s.perfil() == null ? TasteProfile.sinDatos() : s.perfil();
        CandidateSources.Texto texto = CandidateSources.Texto.de(extra.texto(), base);
        TasteProfile perfil = texto == null ? base : texto.aplicar(base);
        int capacidad = limite + limite / CADA_EXPLORACION + LOOKAHEAD + 1;
        var muestra = new ExplorationSample(semilla(s), capacidad + CandidateSources.MAX_POOL);
        CandidateSources.Pool pool = fuentes.generar(s.productos(), s.modelo(), perfil, s.empateAgrupado(), muestra,
                texto, extra.base());
        Set<String> clavesPool = new HashSet<>();
        for (Product p : pool.productos()) clavesPool.add(CandidateSources.clave(p));

        List<Product> principal = completarConCola(s, perfil, pool, clavesPool, limite);
        List<Product> exploracion = new ArrayList<>(pool.exploracion());
        List<Reserva> reservas = new ArrayList<>(pool.reservas().size());
        for (CandidateSources.Reserva r : pool.reservas()) {
            reservas.add(new Reserva(r.rubro(), r.masa(), new ArrayList<>(r.productos())));
        }
        return new Ranking(armar(s, principal, exploracion, reservas, limite), pool.total());
    }

    private List<Product> completarConCola(Solicitud s, TasteProfile perfil, CandidateSources.Pool pool,
                                           Set<String> clavesPool, int limite) {
        List<Product> principal = pool.productos();
        int necesarios = limite + LOOKAHEAD;
        if (principal.size() >= necesarios) return principal;
        int pedir = (int) Math.min((long) s.productos().size(),
                (long) necesarios + principal.size() + limite / CADA_EXPLORACION + 2);
        List<Product> cola = servicio.rankPagina(s.productos(), s.modelo(), perfil, 0, pedir, s.empateAgrupado())
                .productos();
        for (Product p : cola) {
            if (!clavesPool.contains(CandidateSources.clave(p))) principal.add(p);
        }
        return principal;
    }

    private static List<Product> armar(Solicitud s, List<Product> principal, List<Product> exploracion,
                                       List<Reserva> reservas, int limite) {
        List<Product> salida = new ArrayList<>(limite);
        Set<String> emitidas = new HashSet<>();
        Ventana ventana = new Ventana(s.topeCategoria());
        Map<String, Integer> porRubro = new HashMap<>();
        double masaTotal = 0.0;
        for (Reserva r : reservas) masaTotal += r.masa();
        while (salida.size() < limite) {
            Product elegido = null;
            boolean deExploracion = salida.size() % CADA_EXPLORACION == CADA_EXPLORACION - 1;
            if (deExploracion) {
                elegido = tomar(exploracion, emitidas, ventana, false);
            } else if (!reservas.isEmpty() && salida.size() % CADA_RESERVA == CADA_RESERVA / 2 - 1) {
                elegido = deReservas(reservas, masaTotal, porRubro, salida.size(), emitidas, ventana);
            }
            if (elegido == null) elegido = tomar(principal, emitidas, ventana, true);
            if (elegido == null) elegido = tomar(exploracion, emitidas, ventana, true);
            if (elegido == null) break;
            salida.add(elegido);
            emitidas.add(CandidateSources.clave(elegido));
            porRubro.merge(StringUtils.defaultString(elegido.rubro()), 1, Integer::sum);
            ventana.registrar(elegido);
            if (salida.size() % VENTANA == 0) ventana.reiniciar();
        }
        return salida;
    }

    private record Reserva(String rubro, double masa, List<Product> fila) {}

    private static Product deReservas(List<Reserva> reservas, double masaTotal, Map<String, Integer> porRubro,
                                      int emitidos, Set<String> emitidas, Ventana ventana) {
        double[] deficit = new double[reservas.size()];
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < reservas.size(); i++) {
            Reserva r = reservas.get(i);
            deficit[i] = r.masa() / masaTotal * (emitidos + 1) - porRubro.getOrDefault(r.rubro(), 0);
            if (deficit[i] > 0.0) orden.add(i);
        }
        orden.sort((a, b) -> Double.compare(deficit[b], deficit[a]));
        for (int i : orden) {
            Product p = tomar(reservas.get(i).fila(), emitidas, ventana, false);
            if (p != null) return p;
        }
        return null;
    }

    private static Product tomar(List<Product> fila, Set<String> emitidas, Ventana ventana,
                                boolean relajar) {
        int primero = -1;
        int revisados = 0;
        int i = 0;
        while (i < fila.size() && revisados < LOOKAHEAD) {
            Product p = fila.get(i);
            if (emitidas.contains(CandidateSources.clave(p))) {
                fila.remove(i);
            } else if (ventana.admite(p)) {
                return fila.remove(i);
            } else {
                if (primero < 0) primero = i;
                i++;
                revisados++;
            }
        }
        return primero < 0 || !relajar ? null : fila.remove(primero);
    }

    static long semilla(Solicitud s) {
        long dia = LocalDate.ofInstant(s.ahora(), ZoneOffset.UTC).toEpochDay();
        return Objects.hash(s.sujeto(), dia, System.identityHashCode(s.identidadCatalogo()));
    }

    private static final class Ventana {
        private final Map<String, Integer> categorias = new HashMap<>();
        private final Map<String, Integer> marcas = new HashMap<>();
        private final Map<String, Integer> sitios = new HashMap<>();
        private final boolean topeCategoria;

        Ventana(boolean topeCategoria) {
            this.topeCategoria = topeCategoria;
        }

        boolean admite(Product p) {
            return (!topeCategoria || cuenta(categorias, p.categoria()) < MAX_CATEGORIA)
                    && cuenta(marcas, p.marca()) < MAX_MARCA
                    && cuenta(sitios, p.sitio()) < MAX_SITIO;
        }

        void registrar(Product p) {
            sumar(categorias, p.categoria());
            sumar(marcas, p.marca());
            sumar(sitios, p.sitio());
        }

        void reiniciar() {
            categorias.clear();
            marcas.clear();
            sitios.clear();
        }

        private static String normalizar(String valor) {
            return StringUtils.lowerCase(StringUtils.trimToEmpty(valor));
        }

        private static int cuenta(Map<String, Integer> mapa, String valor) {
            String clave = normalizar(valor);
            return clave.isEmpty() ? 0 : mapa.getOrDefault(clave, 0);
        }

        private static void sumar(Map<String, Integer> mapa, String valor) {
            String clave = normalizar(valor);
            if (!clave.isEmpty()) mapa.merge(clave, 1, Integer::sum);
        }
    }
}

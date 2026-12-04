package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class CandidateSources {

    static final int K_PERFIL = 400;
    static final int K_VISUAL = 200;
    static final int K_TENDENCIA = 200;
    static final double PESO_PERFIL = 0.6;
    static final double PESO_VISUAL = 0.25;
    static final double PESO_TENDENCIA = 0.15;
    static final int K_TEXTO = 200;
    static final int K_BASE = 1000;
    static final int MAX_RUBROS_AFINES = 4;
    static final int K_NODO = 20;
    static final int MAX_NODOS_RESERVA = 4;
    static final int MIN_RUBROS_RESERVA = 1;
    static final double PESO_PRECIO_RESERVA = 0.05;
    static final double PESO_AFINIDAD_RESERVA = 0.2;
    static final double PESO_PERFIL_CON_TEXTO = 0.5;
    static final double PESO_VISUAL_CON_TEXTO = 0.2;
    static final double PESO_TEXTO = 0.15;

    private static final Comparator<Vecino> MEJOR_VECINO = Comparator
            .comparingDouble(Vecino::coseno).reversed()
            .thenComparing(Vecino::clave);

    private final RecommendationService servicio;

    public CandidateSources(RecommendationService servicio) {
        this.servicio = servicio;
    }

    public record Reserva(String rubro, double masa, List<Product> productos) {}

    public record Candidato(Product producto, double puntaje) {}

    public record Pool(List<Candidato> candidatos, int total, List<Product> exploracion,
                       List<Reserva> reservas) {
        public Pool(List<Candidato> candidatos, int total, List<Product> exploracion) {
            this(candidatos, total, exploracion, List.of());
        }

        public List<Product> productos() {
            List<Product> lista = new ArrayList<>(candidatos.size());
            for (Candidato c : candidatos) lista.add(c.producto());
            return lista;
        }
    }

    public record BaseTendencia(List<Product> ordenados, boolean completa) {}

    public static final class Texto {
        private final TextSimilarityIndex indice;
        private final double[] puntajes;
        private final double norma;

        private Texto(TextSimilarityIndex indice, double[] puntajes, double norma) {
            this.indice = indice;
            this.puntajes = puntajes;
            this.norma = norma;
        }

        public static Texto de(TextSimilarityIndex indice, TasteProfile perfil) {
            if (indice == null || indice.tamanio() == 0 || perfil == null || !perfil.hayMasaTextual()) return null;
            TextSimilarityIndex.Perfil vector = indice.perfil(perfil.pesosTexto());
            return vector.estaVacio() ? null : new Texto(indice, indice.puntuar(vector), vector.norma());
        }

        public TasteProfile aplicar(TasteProfile perfil) {
            return perfil.conTexto(indice, puntajes, norma);
        }

        double puntajeDe(Product p) {
            return indice.puntaje(puntajes, p.url());
        }
    }

    private record Vecino(Product producto, double coseno, String clave) {}

    private static final class Entrada {
        private final Product producto;
        private double puntaje;

        Entrada(Product producto) {
            this.producto = producto;
        }
    }

    static String clave(Product p) {
        return StringUtils.isNotBlank(p.url()) ? p.url() : "\0" + System.identityHashCode(p);
    }

    static double[] pesos(boolean hayPerfil, boolean hayVisual) {
        double perfil = hayPerfil ? PESO_PERFIL : 0.0;
        double visual = hayVisual ? PESO_VISUAL : 0.0;
        double suma = perfil + visual + PESO_TENDENCIA;
        return new double[]{perfil / suma, visual / suma, PESO_TENDENCIA / suma};
    }

    static double[] pesos(boolean hayPerfil, boolean hayVisual, boolean hayTexto) {
        if (!hayTexto) {
            double[] sinTexto = pesos(hayPerfil, hayVisual);
            return new double[]{sinTexto[0], sinTexto[1], 0.0, sinTexto[2]};
        }
        double perfil = hayPerfil ? PESO_PERFIL_CON_TEXTO : 0.0;
        double visual = hayVisual ? PESO_VISUAL_CON_TEXTO : 0.0;
        double suma = perfil + visual + PESO_TEXTO + PESO_TENDENCIA;
        return new double[]{perfil / suma, visual / suma, PESO_TEXTO / suma, PESO_TENDENCIA / suma};
    }

    static final int MAX_POOL = K_PERFIL + K_VISUAL + K_TEXTO + K_TENDENCIA;

    public BaseTendencia baseTendencia(List<Product> productos, boolean empateAgrupado) {
        RecommendationService.Seleccion seleccion = servicio.seleccion(servicio.desempate(productos, empateAgrupado),
                K_BASE);
        OutfitService.FeedbackModel sinFiltros = OutfitService.FeedbackModel.empty();
        int elegibles = 0;
        for (Product p : productos) {
            if (!RecommendationService.admitido(p, sinFiltros)) continue;
            seleccion.ofrecer(p, servicio.baseMlScore(p), elegibles++);
        }
        return new BaseTendencia(seleccion.ordenados(), elegibles <= K_BASE);
    }

    private static List<Product> tendenciaDeLaBase(BaseTendencia base, OutfitService.FeedbackModel modelo) {
        if (base == null) return null;
        List<Product> tendencia = new ArrayList<>(K_TENDENCIA);
        for (Product p : base.ordenados()) {
            if (!RecommendationService.admitido(p, modelo)) continue;
            tendencia.add(p);
            if (tendencia.size() == K_TENDENCIA) return tendencia;
        }
        return base.completa() ? tendencia : null;
    }

    public Pool generar(List<Product> productos, OutfitService.FeedbackModel modelo, TasteProfile perfil,
                        boolean empateAgrupado) {
        return generar(productos, modelo, perfil, empateAgrupado, null);
    }

    public Pool generar(List<Product> productos, OutfitService.FeedbackModel feedback, TasteProfile perfil,
                        boolean empateAgrupado, ExplorationSample muestra) {
        return generar(productos, feedback, perfil, empateAgrupado, muestra, null, null);
    }

    public Pool generar(List<Product> productos, OutfitService.FeedbackModel feedback, TasteProfile perfil,
                        boolean empateAgrupado, ExplorationSample muestra, Texto texto, BaseTendencia base) {
        OutfitService.FeedbackModel modelo = feedback != null ? feedback : OutfitService.FeedbackModel.empty();
        TasteProfile gusto = perfil == null ? TasteProfile.sinDatos() : perfil;
        boolean hayPerfil = !gusto.vacio();
        boolean hayVisual = gusto.usaEmbeddings();
        boolean hayTexto = texto != null;
        double[] pesos = pesos(hayPerfil, hayVisual, hayTexto);

        RecommendationService.Desempate desempate = servicio.desempate(productos, empateAgrupado);
        List<Product> deLaBase = tendenciaDeLaBase(base, modelo);
        RecommendationService.Seleccion tendencia = servicio.seleccion(desempate,
                deLaBase == null ? K_TENDENCIA : 0);
        RecommendationService.Seleccion delPerfil = servicio.seleccion(desempate, hayPerfil ? K_PERFIL : 0);
        RecommendationService.Seleccion delTexto = servicio.seleccion(desempate, hayTexto ? K_TEXTO : 0);
        Map<String, SeleccionesDeRubro> porRubro = seleccionesPorRubro(desempate, gusto);
        PriorityQueue<Vecino> vecinos = new PriorityQueue<>(K_VISUAL + 1, MEJOR_VECINO.reversed());
        int total = 0;
        for (Product p : productos) {
            if (!RecommendationService.admitido(p, modelo)) continue;
            double coseno = hayVisual ? gusto.similitudVisual(p) : Double.NaN;
            if (deLaBase == null) tendencia.ofrecer(p, servicio.baseMlScore(p), total);
            if (hayPerfil) {
                SeleccionesDeRubro reserva = porRubro.get(p.rubro());
                if (reserva == null) {
                    delPerfil.ofrecer(p, servicio.puntajePerfil(p, gusto, coseno), total);
                } else {
                    double precio = servicio.baseMlScore(p);
                    double afinidad = gusto.afinidad(p, coseno);
                    delPerfil.ofrecer(p, servicio.puntajePerfil(precio, afinidad), total);
                    reserva.para(p, gusto).ofrecer(p, puntajeReserva(p, gusto, precio, afinidad), total);
                }
            }
            if (hayTexto) ofrecerTexto(delTexto, texto, p, total);
            if (!Double.isNaN(coseno)) ofrecerVecino(vecinos, p, coseno);
            if (muestra != null && !gusto.tocado(p)) muestra.ofrecer(p);
            total++;
        }

        Map<String, Entrada> entradas = new LinkedHashMap<>();
        sumar(entradas, deLaBase == null ? tendencia.ordenados() : deLaBase, K_TENDENCIA, pesos[3]);
        if (hayPerfil) sumar(entradas, delPerfil.ordenados(), K_PERFIL, pesos[0]);
        if (hayVisual) sumar(entradas, ordenarVecinos(vecinos), K_VISUAL, pesos[1]);
        if (hayTexto) sumar(entradas, delTexto.ordenados(), K_TEXTO, pesos[2]);

        List<Candidato> ordenados = new ArrayList<>(entradas.size());
        for (Map.Entry<String, Entrada> e : entradas.entrySet()) {
            ordenados.add(new Candidato(e.getValue().producto, e.getValue().puntaje));
        }
        ordenados.sort(Comparator.comparingDouble(Candidato::puntaje).reversed()
                .thenComparing(c -> clave(c.producto())));
        List<Product> exploracion = List.of();
        if (muestra != null) {
            Set<String> clavesPool = new HashSet<>();
            for (Candidato c : ordenados) clavesPool.add(clave(c.producto()));
            exploracion = muestra.sin(clavesPool, muestra.capacidad() - MAX_POOL);
        }
        List<Reserva> reservas = new ArrayList<>(porRubro.size());
        for (TasteProfile.RubroAfin afin : rubrosReservados(gusto)) {
            reservas.add(new Reserva(afin.rubro(), afin.masa(), porRubro.get(afin.rubro()).intercalar()));
        }
        return new Pool(ordenados, total, exploracion, reservas);
    }

    private static double puntajeReserva(Product p, TasteProfile gusto, double base, double afinidad) {
        return gusto.masaDirecta(p) + PESO_AFINIDAD_RESERVA * (afinidad + PESO_PRECIO_RESERVA * base / 100.0);
    }

    private static final class SeleccionesDeRubro {
        private final Map<String, RecommendationService.Seleccion> nodos = new LinkedHashMap<>();
        private final Set<String> categorias = new HashSet<>();
        private final RecommendationService.Seleccion resto;

        SeleccionesDeRubro(RecommendationService.Seleccion resto) {
            this.resto = resto;
        }

        RecommendationService.Seleccion para(Product p, TasteProfile gusto) {
            if (!categorias.contains(p.categoria())) return resto;
            String clave = gusto.nodoDirecto(p);
            RecommendationService.Seleccion nodo = clave == null ? null : nodos.get(clave);
            return nodo != null ? nodo : resto;
        }

        List<Product> intercalar() {
            List<List<Product>> listas = new ArrayList<>(nodos.size());
            for (RecommendationService.Seleccion s : nodos.values()) listas.add(s.ordenados());
            List<Product> salida = new ArrayList<>();
            int ronda = 0;
            boolean quedan = true;
            while (quedan) {
                quedan = false;
                for (List<Product> lista : listas) {
                    if (ronda < lista.size()) {
                        salida.add(lista.get(ronda));
                        quedan = true;
                    }
                }
                ronda++;
            }
            salida.addAll(resto.ordenados());
            return salida;
        }
    }

    private Map<String, SeleccionesDeRubro> seleccionesPorRubro(RecommendationService.Desempate desempate,
                                                                TasteProfile gusto) {
        Map<String, SeleccionesDeRubro> porRubro = new LinkedHashMap<>();
        if (gusto.vacio()) return porRubro;
        for (TasteProfile.RubroAfin afin : rubrosReservados(gusto)) {
            SeleccionesDeRubro rubro = new SeleccionesDeRubro(servicio.seleccion(desempate, K_NODO));
            for (TasteProfile.NodoMasa nodo : gusto.nodosDirectos(afin.rubro(), MAX_NODOS_RESERVA)) {
                rubro.nodos.put(nodo.clave(), servicio.seleccion(desempate, K_NODO));
                rubro.categorias.add(nodo.categoria());
            }
            porRubro.put(afin.rubro(), rubro);
        }
        return porRubro;
    }

    private static List<TasteProfile.RubroAfin> rubrosReservados(TasteProfile gusto) {
        List<TasteProfile.RubroAfin> rubros = gusto.rubrosAfines(MAX_RUBROS_AFINES);
        return rubros.size() < MIN_RUBROS_RESERVA ? List.of() : rubros;
    }

    private static void ofrecerTexto(RecommendationService.Seleccion seleccion, Texto texto, Product p,
                                     int posicion) {
        double puntaje = texto.puntajeDe(p);
        if (puntaje > 0.0) seleccion.ofrecer(p, puntaje, posicion);
    }

    private static void sumar(Map<String, Entrada> entradas, List<Product> ranking, int k, double peso) {
        for (int i = 0; i < ranking.size(); i++) {
            Product p = ranking.get(i);
            Entrada e = entradas.computeIfAbsent(clave(p), c -> new Entrada(p));
            e.puntaje += peso * (1.0 - (double) i / k);
        }
    }

    private static void ofrecerVecino(PriorityQueue<Vecino> mejores, Product p, double coseno) {
        if (mejores.size() >= K_VISUAL && coseno < mejores.peek().coseno()) return;
        Vecino candidato = new Vecino(p, coseno, clave(p));
        if (mejores.size() < K_VISUAL) {
            mejores.add(candidato);
        } else if (MEJOR_VECINO.compare(candidato, mejores.peek()) < 0) {
            mejores.poll();
            mejores.add(candidato);
        }
    }

    private static List<Product> ordenarVecinos(PriorityQueue<Vecino> mejores) {
        Vecino[] ordenados = mejores.toArray(new Vecino[0]);
        Arrays.sort(ordenados, MEJOR_VECINO);
        List<Product> lista = new ArrayList<>(ordenados.length);
        for (Vecino v : ordenados) lista.add(v.producto());
        return lista;
    }
}

package ar.scraper.outfits;

import ar.scraper.feedback.RecomendacionEventoRegistrado;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class TasteProfile {

    private static final double PESO_LIKE = 3.0;
    private static final double PESO_FAVORITO = 3.0;
    private static final double PISO_FAVORITO = 0.5;
    private static final double PESO_VER = 2.0;
    private static final double PESO_DETALLE = 1.0;
    private static final double PESO_IMPRESION = 0.5;
    private static final double PESO_DISLIKE = -3.0;
    private static final int DWELL_MINIMO_MS = 2000;
    private static final double VIDA_MEDIA_DIAS = 14.0;
    private static final Duration VENTANA_SESION = Duration.ofMinutes(30);
    private static final double FACTOR_SESION = 2.0;
    private static final double ENCOGIMIENTO = 3.0;
    private static final double PESO_TAXONOMIA = 0.6;
    private static final double PESO_MARCA = 0.25;
    private static final double PESO_VISUAL = 0.15;
    private static final double PESO_TAXONOMIA_EMBEBIDO = 0.45;
    private static final double PESO_MARCA_EMBEBIDO = 0.20;
    private static final double PESO_VISUAL_EMBEBIDO = 0.10;
    private static final double PESO_EMBEBIDO = 0.25;
    private static final double PESO_TAXONOMIA_TEXTO = 0.40;
    private static final double PESO_MARCA_TEXTO = 0.15;
    private static final double PESO_VISUAL_TEXTO = 0.10;
    private static final double PESO_TEXTO = 0.35;
    private static final double PESO_TAXONOMIA_EMBEBIDO_TEXTO = 0.30;
    private static final double PESO_MARCA_EMBEBIDO_TEXTO = 0.10;
    private static final double PESO_VISUAL_EMBEBIDO_TEXTO = 0.05;
    private static final double PESO_TEXTO_EMBEBIDO = 0.30;
    private static final double NORMA_MINIMA = 1e-6;
    private static final int MUESTRA_CALIBRACION = 2000;
    private static final long SEMILLA_CALIBRACION = 42L;
    private static final double MILLIS_POR_DIA = 86_400_000.0;
    private static final String RUBRO_VISUAL = "indumentaria";
    private static final TasteProfile VACIO =
            new TasteProfile(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), null, ImageEmbeddingIndex.sinDatos(),
                    Map.of(), Map.of(), null);

    private final Map<String, Nodo> raices;
    private final Map<String, Double> marcas;
    private final Map<String, Double> colores;
    private final Map<String, Double> estampados;
    private final Map<String, Double> escotes;
    private final Centroide centroide;
    private final ImageEmbeddingIndex indice;
    private final Map<String, Double> pesosPorUrl;
    private final Map<String, Map<String, Double>> masaExplicita;
    private final TextoPerfil texto;

    private TasteProfile(Map<String, Nodo> raices, Map<String, Double> marcas, Map<String, Double> colores,
                         Map<String, Double> estampados, Map<String, Double> escotes, Centroide centroide,
                         ImageEmbeddingIndex indice, Map<String, Double> pesosPorUrl,
                         Map<String, Map<String, Double>> masaExplicita, TextoPerfil texto) {
        this.texto = texto;
        this.pesosPorUrl = pesosPorUrl;
        this.masaExplicita = masaExplicita;
        this.centroide = centroide;
        this.indice = indice;
        this.raices = raices;
        this.marcas = marcas;
        this.colores = colores;
        this.estampados = estampados;
        this.escotes = escotes;
    }

    private static final class Nodo {
        private double suma;
        private double evidencia;
        private double afinidad;
        private final Map<String, Nodo> hijos = new HashMap<>();

        void sumar(double peso) {
            suma += peso;
            evidencia += Math.abs(peso);
        }

        Nodo hijo(String clave) {
            return hijos.computeIfAbsent(clave, k -> new Nodo());
        }

        void calcular(double afinidadPadre) {
            afinidad = (suma + ENCOGIMIENTO * afinidadPadre) / (evidencia + ENCOGIMIENTO);
            for (Nodo h : hijos.values()) h.calcular(afinidad);
        }
    }

    private static final class Acumulado {
        private final Map<String, Nodo> raices = new HashMap<>();
        private final Map<String, Nodo> marcas = new HashMap<>();
        private final Map<String, Nodo> colores = new HashMap<>();
        private final Map<String, Nodo> estampados = new HashMap<>();
        private final Map<String, Nodo> escotes = new HashMap<>();
        private final Map<String, Double> pesosPorUrl = new HashMap<>();
        private final Map<String, Map<String, Double>> masaExplicita = new HashMap<>();
        private final ImageEmbeddingIndex indice;
        private final float[] suma;
        private double pesoEmbebido;

        Acumulado(ImageEmbeddingIndex indice) {
            this.indice = indice;
            this.suma = indice.habilitado() ? new float[indice.dimension()] : null;
        }

        void agregar(Product p, double peso, boolean explicito) {
            if (explicito && StringUtils.isNotBlank(p.rubro())) {
                masaExplicita.computeIfAbsent(p.rubro(), k -> new HashMap<>())
                        .merge(hoja(p), peso, Double::sum);
            }
            if (p.url() != null) pesosPorUrl.merge(p.url(), peso, Double::sum);
            taxonomia(p, peso);
            sumar(marcas, p.marca(), peso);
            embeber(p, peso);
            if (!RUBRO_VISUAL.equals(p.rubro()) || p.visual() == null) return;
            sumar(colores, p.visual().colorDominante(), peso);
            sumar(estampados, p.visual().estampado(), peso);
            sumar(escotes, p.visual().escote(), peso);
        }

        private static String hoja(Product p) {
            return StringUtils.defaultString(p.categoria()) + "|" + StringUtils.defaultString(p.subCategoria());
        }

        private void embeber(Product p, double peso) {
            if (suma == null || !RUBRO_VISUAL.equals(p.rubro())) return;
            int slot = indice.slot(p.imagenUrl());
            if (slot < 0) return;
            indice.acumular(suma, slot, peso);
            pesoEmbebido += Math.abs(peso);
        }

        private Centroide centroide() {
            if (suma == null || pesoEmbebido == 0.0) return null;
            double norma2 = 0.0;
            for (float v : suma) norma2 += (double) v * v;
            double norma = Math.sqrt(norma2);
            if (norma < NORMA_MINIMA) return null;
            float inversa = (float) (1.0 / norma);
            for (int i = 0; i < suma.length; i++) suma[i] *= inversa;
            return Centroide.calibrar(suma, indice);
        }

        private void taxonomia(Product p, double peso) {
            if (StringUtils.isBlank(p.rubro())) return;
            Nodo rubro = raices.computeIfAbsent(p.rubro(), k -> new Nodo());
            rubro.sumar(peso);
            if (StringUtils.isBlank(p.categoria())) return;
            Nodo categoria = rubro.hijo(p.categoria());
            categoria.sumar(peso);
            if (StringUtils.isNotBlank(p.subCategoria())) categoria.hijo(p.subCategoria()).sumar(peso);
        }

        private static void sumar(Map<String, Nodo> destino, String clave, double peso) {
            if (StringUtils.isBlank(clave)) return;
            destino.computeIfAbsent(clave, k -> new Nodo()).sumar(peso);
        }

        TasteProfile cerrar() {
            for (Nodo n : raices.values()) n.calcular(0.0);
            return new TasteProfile(raices, hojas(marcas), hojas(colores), hojas(estampados), hojas(escotes),
                    centroide(), indice, pesosPorUrl, masaExplicita, null);
        }

        private static Map<String, Double> hojas(Map<String, Nodo> nodos) {
            Map<String, Double> afinidades = new HashMap<>(nodos.size() * 2);
            for (Map.Entry<String, Nodo> e : nodos.entrySet()) {
                afinidades.put(e.getKey(), e.getValue().suma / (e.getValue().evidencia + ENCOGIMIENTO));
            }
            return afinidades;
        }
    }

    public static TasteProfile construir(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo,
                                         Instant ahora) {
        return construir(eventos, catalogo, ahora, ImageEmbeddingIndex.sinDatos());
    }

    public record Favorito(String url, Instant agregadoEn) {}

    public static TasteProfile construir(List<RecomendacionEventoRegistrado> eventos, List<Product> catalogo,
                                         Instant ahora, ImageEmbeddingIndex indice) {
        return construir(eventos, List.of(), catalogo, ahora, indice);
    }

    public static TasteProfile construir(List<RecomendacionEventoRegistrado> eventos, List<Favorito> favoritos,
                                         List<Product> catalogo, Instant ahora, ImageEmbeddingIndex indice) {
        List<RecomendacionEventoRegistrado> evs = eventos == null ? List.of() : eventos;
        List<Favorito> favs = favoritos == null ? List.of() : favoritos;
        if ((evs.isEmpty() && favs.isEmpty()) || catalogo == null) return VACIO;
        Instant ultimo = evs.isEmpty() ? Instant.MIN : ultimoEvento(evs);
        Map<String, Product> productos = productosTocados(evs, favs, catalogo);
        Acumulado acumulado = new Acumulado(indice == null ? ImageEmbeddingIndex.sinDatos() : indice);
        boolean hayEvidencia = false;
        for (RecomendacionEventoRegistrado e : evs) {
            Product p = productos.get(e.url());
            double peso = p == null ? 0.0 : pesoPonderado(e, ultimo, ahora);
            if (peso == 0.0) continue;
            acumulado.agregar(p, peso, !"impresion".equals(e.tipo()));
            hayEvidencia = true;
        }
        for (Favorito f : favs) {
            Product p = f == null ? null : productos.get(f.url());
            if (p == null) continue;
            acumulado.agregar(p, pesoFavorito(f, ahora), true);
            hayEvidencia = true;
        }
        return hayEvidencia ? acumulado.cerrar() : VACIO;
    }

    private static double pesoFavorito(Favorito f, Instant ahora) {
        if (f.agregadoEn() == null) return PESO_FAVORITO * PISO_FAVORITO;
        double edadDias = Math.max(0.0, Duration.between(f.agregadoEn(), ahora).toMillis() / MILLIS_POR_DIA);
        double decaimiento = Math.pow(0.5, edadDias / VIDA_MEDIA_DIAS);
        return PESO_FAVORITO * Math.max(PISO_FAVORITO, decaimiento);
    }

    public record RubroAfin(String rubro, double masa) {}

    public List<RubroAfin> rubrosAfines(int max) {
        List<RubroAfin> positivos = new ArrayList<>();
        for (Map.Entry<String, Map<String, Double>> e : masaExplicita.entrySet()) {
            double masa = 0.0;
            for (double hoja : e.getValue().values()) {
                if (hoja > 0.0) masa += hoja;
            }
            if (masa > 0.0) positivos.add(new RubroAfin(e.getKey(), masa));
        }
        positivos.sort((x, y) -> {
            int c = Double.compare(y.masa(), x.masa());
            return c != 0 ? c : x.rubro().compareTo(y.rubro());
        });
        return positivos.size() <= max ? positivos : new ArrayList<>(positivos.subList(0, max));
    }

    public record NodoMasa(String clave, String categoria, double masa) {}

    public String nodoDirecto(Product p) {
        Nodo rubro = raices.get(p.rubro());
        if (rubro == null) return null;
        Nodo categoria = rubro.hijos.get(p.categoria());
        if (categoria == null) return null;
        return categoria.hijos.containsKey(p.subCategoria())
                ? p.categoria() + "|" + p.subCategoria() : p.categoria();
    }

    public List<NodoMasa> nodosDirectos(String rubro, int max) {
        Nodo raiz = raices.get(rubro);
        List<NodoMasa> nodos = new ArrayList<>();
        if (raiz == null) return nodos;
        for (Map.Entry<String, Nodo> c : raiz.hijos.entrySet()) {
            if (c.getValue().suma > 0.0) nodos.add(new NodoMasa(c.getKey(), c.getKey(), c.getValue().suma));
            for (Map.Entry<String, Nodo> s : c.getValue().hijos.entrySet()) {
                if (s.getValue().suma > 0.0) nodos.add(new NodoMasa(c.getKey() + "|" + s.getKey(), c.getKey(), s.getValue().suma));
            }
        }
        nodos.sort((x, y) -> {
            int c = Double.compare(y.masa(), x.masa());
            return c != 0 ? c : x.clave().compareTo(y.clave());
        });
        return nodos.size() <= max ? nodos : new ArrayList<>(nodos.subList(0, max));
    }

    public double masaDirecta(Product p) {
        Nodo rubro = raices.get(p.rubro());
        if (rubro == null) return 0.0;
        Nodo categoria = rubro.hijos.get(p.categoria());
        if (categoria == null) return 0.0;
        Nodo sub = categoria.hijos.get(p.subCategoria());
        return sub == null ? categoria.suma : sub.suma;
    }

    public static TasteProfile sinDatos() {
        return VACIO;
    }

    public boolean vacio() {
        return this == VACIO || raices.isEmpty() && marcas.isEmpty();
    }

    public double afinidad(Product p) {
        if (vacio()) return 0.0;
        int slot = slotEmbebible(p);
        return slot >= 0 ? afinidadConCoseno(p, indice.coseno(centroide.vector, slot)) : afinidadSinEmbedding(p);
    }

    public double afinidad(Product p, double coseno) {
        if (vacio()) return 0.0;
        return Double.isNaN(coseno) ? afinidadSinEmbedding(p) : afinidadConCoseno(p, coseno);
    }

    private double afinidadConCoseno(Product p, double coseno) {
        return recortar(parteBarata(p) + PESO_EMBEBIDO * afinidadEmbebida(coseno));
    }

    private double afinidadSinEmbedding(Product p) {
        if (texto != null) {
            return recortar(PESO_TAXONOMIA_TEXTO * afinidadTaxonomia(p)
                    + PESO_MARCA_TEXTO * marcas.getOrDefault(p.marca(), 0.0)
                    + PESO_VISUAL_TEXTO * afinidadVisual(p)
                    + PESO_TEXTO * texto.afinidad(p));
        }
        double bruta = PESO_TAXONOMIA * afinidadTaxonomia(p)
                + PESO_MARCA * marcas.getOrDefault(p.marca(), 0.0)
                + PESO_VISUAL * afinidadVisual(p);
        return recortar(bruta);
    }

    public TasteProfile conTexto(TextSimilarityIndex indice, double[] puntajes, double norma) {
        if (vacio() || indice == null || norma < NORMA_MINIMA) return this;
        TextoPerfil calibrado = TextoPerfil.calibrar(indice, puntajes, norma);
        if (calibrado == null) return this;
        return new TasteProfile(raices, marcas, colores, estampados, escotes, centroide, this.indice,
                pesosPorUrl, masaExplicita, calibrado);
    }

    private static final class TextoPerfil {
        private final TextSimilarityIndex indice;
        private final double[] puntajes;
        private final double normaInversa;
        private final double media;
        private final double desvio;

        private TextoPerfil(TextSimilarityIndex indice, double[] puntajes, double normaInversa, double media,
                            double desvio) {
            this.indice = indice;
            this.puntajes = puntajes;
            this.normaInversa = normaInversa;
            this.media = media;
            this.desvio = desvio;
        }

        static TextoPerfil calibrar(TextSimilarityIndex indice, double[] puntajes, double norma) {
            int n = puntajes.length;
            if (n == 0) return null;
            double inversa = 1.0 / norma;
            int muestras = Math.min(MUESTRA_CALIBRACION, n);
            Random azar = new Random(SEMILLA_CALIBRACION);
            double suma = 0.0;
            double sumaCuadrados = 0.0;
            for (int i = 0; i < muestras; i++) {
                double c = puntajes[azar.nextInt(n)] * inversa;
                suma += c;
                sumaCuadrados += c * c;
            }
            double media = suma / muestras;
            double desvio = Math.sqrt(Math.max(0.0, sumaCuadrados / muestras - media * media));
            return desvio < NORMA_MINIMA ? null : new TextoPerfil(indice, puntajes, inversa, media, desvio);
        }

        double afinidad(Product p) {
            int ordinal = indice.ordinal(p.url());
            if (ordinal < 0) return 0.0;
            double coseno = puntajes[ordinal] * normaInversa;
            return recortar((coseno - media) / (2.0 * desvio));
        }
    }

    public Map<String, Double> pesosTexto() {
        return Collections.unmodifiableMap(pesosPorUrl);
    }

    public boolean hayMasaTextual() {
        for (double peso : pesosPorUrl.values()) {
            if (peso > 0.0) return true;
        }
        return false;
    }

    public boolean usaEmbeddings() {
        return centroide != null;
    }

    public double similitudVisual(Product p) {
        int slot = slotEmbebible(p);
        return slot < 0 ? Double.NaN : indice.coseno(centroide.vector, slot);
    }

    public boolean tocado(Product p) {
        if (vacio() || StringUtils.isBlank(p.rubro())) return false;
        Nodo rubro = raices.get(p.rubro());
        return rubro != null && rubro.hijos.containsKey(p.categoria());
    }

    public double cotaBarata(Product p) {
        if (centroide == null || slotEmbebible(p) < 0) return Double.NaN;
        return parteBarata(p);
    }

    public static double afinidadMinima(double parteBarata) {
        return recortar(parteBarata - PESO_EMBEBIDO);
    }

    public static double afinidadMaxima(double parteBarata) {
        return recortar(parteBarata + PESO_EMBEBIDO);
    }

    private int slotEmbebible(Product p) {
        if (centroide == null || !RUBRO_VISUAL.equals(p.rubro())) return -1;
        return indice.slot(p.imagenUrl());
    }

    private double parteBarata(Product p) {
        if (texto != null) {
            return PESO_TAXONOMIA_EMBEBIDO_TEXTO * afinidadTaxonomia(p)
                    + PESO_MARCA_EMBEBIDO_TEXTO * marcas.getOrDefault(p.marca(), 0.0)
                    + PESO_VISUAL_EMBEBIDO_TEXTO * afinidadVisual(p)
                    + PESO_TEXTO_EMBEBIDO * texto.afinidad(p);
        }
        return PESO_TAXONOMIA_EMBEBIDO * afinidadTaxonomia(p)
                + PESO_MARCA_EMBEBIDO * marcas.getOrDefault(p.marca(), 0.0)
                + PESO_VISUAL_EMBEBIDO * afinidadVisual(p);
    }

    private static double recortar(double valor) {
        return Math.max(-1.0, Math.min(1.0, valor));
    }

    private double afinidadEmbebida(double coseno) {
        double z = (coseno - centroide.media) / (2.0 * centroide.desvio);
        return recortar(z);
    }

    private static final class Centroide {
        private final ImageEmbeddingIndex.Consulta vector;
        private final double media;
        private final double desvio;

        private Centroide(ImageEmbeddingIndex.Consulta vector, double media, double desvio) {
            this.vector = vector;
            this.media = media;
            this.desvio = desvio;
        }

        static Centroide calibrar(float[] vector, ImageEmbeddingIndex indice) {
            int n = indice.size();
            int muestras = Math.min(MUESTRA_CALIBRACION, n);
            Random azar = new Random(SEMILLA_CALIBRACION);
            ImageEmbeddingIndex.Consulta consulta = indice.consulta(vector);
            double suma = 0.0;
            double sumaCuadrados = 0.0;
            for (int i = 0; i < muestras; i++) {
                double c = indice.coseno(consulta, azar.nextInt(n));
                suma += c;
                sumaCuadrados += c * c;
            }
            double media = suma / muestras;
            double desvio = Math.sqrt(Math.max(0.0, sumaCuadrados / muestras - media * media));
            return desvio < NORMA_MINIMA ? null : new Centroide(consulta, media, desvio);
        }
    }

    private double afinidadTaxonomia(Product p) {
        Nodo rubro = raices.get(p.rubro());
        if (rubro == null) return 0.0;
        Nodo categoria = rubro.hijos.get(p.categoria());
        if (categoria == null) return rubro.afinidad;
        Nodo sub = categoria.hijos.get(p.subCategoria());
        return sub == null ? categoria.afinidad : sub.afinidad;
    }

    private double afinidadVisual(Product p) {
        Product.VisualAttrs v = p.visual();
        if (v == null || !RUBRO_VISUAL.equals(p.rubro())) return 0.0;
        double suma = 0.0;
        int presentes = 0;
        if (StringUtils.isNotBlank(v.colorDominante())) {
            suma += colores.getOrDefault(v.colorDominante(), 0.0);
            presentes++;
        }
        if (StringUtils.isNotBlank(v.estampado())) {
            suma += estampados.getOrDefault(v.estampado(), 0.0);
            presentes++;
        }
        if (StringUtils.isNotBlank(v.escote())) {
            suma += escotes.getOrDefault(v.escote(), 0.0);
            presentes++;
        }
        return presentes == 0 ? 0.0 : suma / presentes;
    }

    private static Instant ultimoEvento(List<RecomendacionEventoRegistrado> eventos) {
        Instant ultimo = Instant.MIN;
        for (RecomendacionEventoRegistrado e : eventos) {
            if (e.ocurridoEn().isAfter(ultimo)) ultimo = e.ocurridoEn();
        }
        return ultimo;
    }

    private static Map<String, Product> productosTocados(List<RecomendacionEventoRegistrado> eventos,
                                                         List<Favorito> favoritos, List<Product> catalogo) {
        Set<String> urls = new HashSet<>();
        for (RecomendacionEventoRegistrado e : eventos) {
            if (StringUtils.isNotBlank(e.url())) urls.add(e.url());
        }
        for (Favorito f : favoritos) {
            if (f != null && StringUtils.isNotBlank(f.url())) urls.add(f.url());
        }
        Map<String, Product> encontrados = new HashMap<>();
        for (Product p : catalogo) {
            if (p.url() != null && urls.contains(p.url())) encontrados.putIfAbsent(p.url(), p);
        }
        return encontrados;
    }

    private static double pesoPonderado(RecomendacionEventoRegistrado e, Instant ultimo, Instant ahora) {
        double base = pesoBase(e);
        if (base == 0.0) return 0.0;
        double edadDias = Math.max(0.0, Duration.between(e.ocurridoEn(), ahora).toMillis() / MILLIS_POR_DIA);
        double decaimiento = Math.pow(0.5, edadDias / VIDA_MEDIA_DIAS);
        boolean enSesion = Duration.between(e.ocurridoEn(), ultimo).compareTo(VENTANA_SESION) <= 0;
        return base * decaimiento * (enSesion ? FACTOR_SESION : 1.0);
    }

    private static double pesoBase(RecomendacionEventoRegistrado e) {
        return switch (StringUtils.defaultString(e.tipo())) {
            case "like" -> PESO_LIKE;
            case "favorito" -> PESO_FAVORITO;
            case "ver" -> PESO_VER;
            case "detalle" -> PESO_DETALLE;
            case "impresion" -> e.dwellMs() != null && e.dwellMs() >= DWELL_MINIMO_MS ? PESO_IMPRESION : 0.0;
            case "dislike" -> PESO_DISLIKE;
            default -> 0.0;
        };
    }
}

package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosSuplemento;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class IndiceDeSuplementos {

    private volatile Indice vigente;

    Map<String, List<Product>> porSubtipo(List<Product> catalogo) {
        Indice indice = vigente;
        if (indice != null && indice.origen().get() == catalogo && indice.tamanio() == catalogo.size()) {
            return indice.porSubtipo();
        }
        Map<String, List<Product>> nuevo = indexar(catalogo);
        vigente = new Indice(new WeakReference<>(catalogo), catalogo.size(), nuevo);
        return nuevo;
    }

    private static Map<String, List<Product>> indexar(List<Product> catalogo) {
        Map<String, List<Product>> porSubtipo = new HashMap<>();
        for (Product p : catalogo) {
            if (AtributosSuplemento.aplicaA(p.categoria(), p.rubro())
                    && p.atributos() instanceof AtributosSuplemento a && a.conSubtipo()) {
                porSubtipo.computeIfAbsent(a.subtipo(), k -> new ArrayList<>()).add(p);
            }
        }
        porSubtipo.replaceAll((subtipo, productos) -> List.copyOf(productos));
        return Map.copyOf(porSubtipo);
    }

    private record Indice(WeakReference<List<Product>> origen, int tamanio, Map<String, List<Product>> porSubtipo) { }
}

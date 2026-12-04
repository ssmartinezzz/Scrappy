package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.Set;
import java.util.function.Consumer;

public final class RasgosBase implements ExtractorDeRasgos {

    private static final String PREFIJO_MARCA = "m:";
    private static final String PREFIJO_CATEGORIA = "c:";
    private static final String PREFIJO_SUBCATEGORIA = "s:";
    private static final String PREFIJO_DEPORTE = "d:";
    private static final Set<String> CENTINELAS = Set.of("desconocida", "ninguna");

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        campo(rasgos, PREFIJO_MARCA, p.marca());
        campo(rasgos, PREFIJO_CATEGORIA, p.categoria());
        campo(rasgos, PREFIJO_SUBCATEGORIA, p.subCategoria());
        campo(rasgos, PREFIJO_DEPORTE, p.deporte());
    }

    private static void campo(Consumer<String> rasgos, String prefijo, String valor) {
        String normalizado = TextSimilarityIndex.normalizar(valor).trim();
        if (normalizado.isEmpty() || CENTINELAS.contains(normalizado)) return;
        rasgos.accept(prefijo + normalizado);
    }
}

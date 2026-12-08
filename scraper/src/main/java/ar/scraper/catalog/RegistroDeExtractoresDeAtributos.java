package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.SinAtributos;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RegistroDeExtractoresDeAtributos {

    private static final RegistroDeExtractoresDeAtributos POR_DEFECTO =
            new RegistroDeExtractoresDeAtributos(List.of());

    private final Map<String, ExtractorDeAtributos> porCategoria = new HashMap<>();

    public RegistroDeExtractoresDeAtributos(List<ExtractorDeAtributos> extractores) {
        for (ExtractorDeAtributos extractor : extractores) {
            for (String categoria : extractor.categorias()) {
                String clave = clave(categoria);
                if (clave.isEmpty()) {
                    throw new IllegalArgumentException("categoria vacia en " + extractor.getClass().getName());
                }
                ExtractorDeAtributos previo = porCategoria.putIfAbsent(clave, extractor);
                if (previo != null) {
                    throw new IllegalArgumentException("categoria duplicada: " + clave);
                }
            }
        }
    }

    public static RegistroDeExtractoresDeAtributos porDefecto() {
        return POR_DEFECTO;
    }

    public Atributos extraer(Product p) {
        ExtractorDeAtributos extractor = porCategoria.get(clave(p.categoria()));
        if (extractor == null) return SinAtributos.INSTANCIA;
        Atributos atributos = extractor.extraer(p);
        return atributos == null ? SinAtributos.INSTANCIA : atributos;
    }

    private static String clave(String categoria) {
        return StringUtils.trimToEmpty(categoria);
    }
}

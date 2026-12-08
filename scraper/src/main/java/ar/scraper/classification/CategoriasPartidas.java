package ar.scraper.classification;

import java.util.Map;
import java.util.Set;

public final class CategoriasPartidas {

    public static final String ACCESORIO_DE_CELULAR = "Accesorio de Celular";
    public static final String INSUMO_DE_IMPRESION = "Insumo de Impresión";
    public static final String CORREA_DE_RELOJ = "Correa de Reloj";
    public static final String PASTA_TERMICA = "Pasta Térmica";
    public static final String REPUESTO_DE_ELECTRODOMESTICO = "Repuesto de Electrodoméstico";
    public static final String SOPORTE_TV = "Soporte TV";

    private static final Map<String, String> ORIGEN_POR_DESTINO = Map.of(
        ACCESORIO_DE_CELULAR, "Celular",
        INSUMO_DE_IMPRESION, "Impresión",
        CORREA_DE_RELOJ, "Reloj",
        PASTA_TERMICA, "Cooler",
        REPUESTO_DE_ELECTRODOMESTICO, "Pequeño Electrodoméstico",
        SOPORTE_TV, "TV y Audio");

    private CategoriasPartidas() {
    }

    public static Set<String> destinos() {
        return ORIGEN_POR_DESTINO.keySet();
    }

    public static boolean esDestino(String categoria) {
        return categoria != null && ORIGEN_POR_DESTINO.containsKey(categoria);
    }

    public static boolean volveriaAlOrigen(String actual, String propuesta) {
        return actual != null && propuesta != null && propuesta.equals(ORIGEN_POR_DESTINO.get(actual));
    }
}

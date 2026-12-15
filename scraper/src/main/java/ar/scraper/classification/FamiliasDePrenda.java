package ar.scraper.classification;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class FamiliasDePrenda {

    private static final String FAMILIAS =
        "calzado|Zapatilla,Zapatilla Urbana,Zapatilla Running,Zapatilla Skate,Zapatilla Entrenamiento,Zapatilla Trekking,"
            + "Sneaker,Botines,Botas,Borcego,Zapato,Mocasin,Ojotas,Pantufla,Sandalia;"
            + "torso|Remera,Casaca,Musculosa,Chomba,Top,Top Deportivo,Buzo,Campera,Puffer,Piloto,Chaleco,Saco,Sweater,"
            + "Camisa,Camisaco,Traje,Corpino;"
            + "piernas|Pantalón,Jogging,Baggy,Jean,Calza,Short,Bermuda,Pollera,Vestido,Enterito,Malla;"
            + "interior|Calzoncillos,Bombacha;"
            + "medias|Medias;"
            + "accesorio|Gorra,Gorro,Vincha,Bandana,Bufanda,Guantes,Lentes,Cinturón,Billetera;"
            + "corbata|Corbata;"
            + "body|Body;"
            + "bolso|Mochila,Bolso,Riñonera";

    private static final Map<String, String> FAMILIA_POR_CATEGORIA = indexar();

    private FamiliasDePrenda() {
    }

    public static boolean esPrenda(String categoria) {
        return familiaDe(categoria).isPresent();
    }

    public static boolean cruzaDeFamilia(String actual, String propuesta) {
        Optional<String> deActual = familiaDe(actual);
        Optional<String> dePropuesta = familiaDe(propuesta);
        return deActual.isPresent() && dePropuesta.isPresent() && !deActual.equals(dePropuesta);
    }

    private static Optional<String> familiaDe(String categoria) {
        return categoria == null ? Optional.empty() : Optional.ofNullable(FAMILIA_POR_CATEGORIA.get(categoria));
    }

    private static Map<String, String> indexar() {
        Map<String, String> indice = new HashMap<>();
        for (String familia : FAMILIAS.split(";")) {
            String[] partes = familia.split("\\|");
            Arrays.stream(partes[1].split(",")).forEach(categoria -> indice.put(categoria, partes[0]));
        }
        return Map.copyOf(indice);
    }
}

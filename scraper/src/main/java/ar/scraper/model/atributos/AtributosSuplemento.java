package ar.scraper.model.atributos;

import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;

import java.util.Set;

public record AtributosSuplemento(
        String subtipo,
        FamiliaDeTamanio tamanioFamilia,
        double tamanioValor) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of(
            "Suplemento", "Proteína", "Creatina", "Colágeno", "Magnesio",
            "Pre-Workout", "BCAA", "Vitaminas", "Quemadores", "Gainer", "Alimentos",
            "Snack Proteico", "Pancake Proteico", "Barra Proteica",
            "Proteína Isolada", "Proteína Vegetal");

    public static final String CATEGORIA_SIN_CLASIFICAR = "Otros";
    public static final String RUBRO = "suplementos";

    public static boolean aplicaA(String categoria, String rubro) {
        if (categoria == null) return false;
        return CATEGORIAS.contains(categoria)
                || (CATEGORIA_SIN_CLASIFICAR.equals(categoria) && RUBRO.equals(rubro));
    }

    public static final AtributosSuplemento SIN_DATOS =
            new AtributosSuplemento("", FamiliaDeTamanio.DESCONOCIDA, 0.0);

    public AtributosSuplemento {
        subtipo = subtipo == null ? "" : subtipo;
        if (tamanioFamilia == null || tamanioValor <= 0.0) {
            tamanioFamilia = FamiliaDeTamanio.DESCONOCIDA;
            tamanioValor = 0.0;
        }
    }

    public boolean conSubtipo() {
        return !subtipo.isEmpty();
    }
}

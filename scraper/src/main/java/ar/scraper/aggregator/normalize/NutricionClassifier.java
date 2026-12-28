package ar.scraper.aggregator.normalize;

import java.util.regex.Pattern;

final class NutricionClassifier implements FamiliaClassifier {

    private static final Pattern DOSIS = Pattern.compile("\\b\\d+ ?(?:caps|capsulas|tabs|tabletas|comprimidos|softgels|gummies|gomitas)\\b"
            + "|\\bgummies \\d+ ?mg\\b");
    private static final Pattern NO_ES_UNA_DOSIS = Pattern.compile("\\b(?:cafe|cafes|cafetera|nespresso|dolce|espresso|portacapsulas"
            + "|organizador|dispenser|lavavajillas|cloro|perros?|gatos?|mascotas?)\\b");

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.empiezaCon(GarmentTaxonomy.KW_ROPA_O_CALZADO_LIDER)) return "";
        String t = sinMarcasQueNombranProteina(texto.normalizado());
        boolean cabezaDeProteina = GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA);
        if (!(cabezaDeProteina && esCombo(t))
                && GarmentTaxonomy.anyMatch(t.replace("(con creatina)", ""), GarmentTaxonomy.KW_CREATINA)) return "Creatina";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_BARRA))   return "Barra Proteica";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_PANCAKE)) return "Pancake Proteico";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_SNACK))   return "Snack Proteico";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_GAINERS))          return "Gainer";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PRE_WORKOUT_SUP))  return "Pre-Workout";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_VEGETAL)
                || (cabezaDeProteina
                    && GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_VEGETAL_RECLAMO)))
            return "Proteína Vegetal";
        if ((GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_ISOLADA)
                    && !GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_ISOLADA_VETO))
                || (cabezaDeProteina
                    && (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_ISOLADA_PROCESO)
                     || GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_PROTEINA_ISOLADA_MARCA))))
            return "Proteína Isolada";
        if (cabezaDeProteina)                                                 return "Proteína";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_COLAGENO))         return "Colágeno";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_MAGNESIO)
                && !GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_BEBIDA_ISOTONICA)) return "Magnesio";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_BCAA_SUP))         return "BCAA";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_BEBIDA_ISOTONICA)) return "Suplemento";
        if (!esCombo(t) && GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_AMINO_SUELTO)) return "BCAA";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_VITAMINAS))        return "Vitaminas";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_QUEMADORES))       return "Quemadores";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_SUPLEMENTO)
                && !GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_SUPLEMENTO_VETO))
            return "Suplemento";
        if (texto.empiezaCon(GarmentTaxonomy.KW_CAFEINA_LIDER) || esUnaDosis(t)) return "Suplemento";
        if (GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_COMIDA)
                && !GarmentTaxonomy.anyMatch(t, GarmentTaxonomy.KW_COMIDA_VETO))
            return "Alimentos";
        return "";
    }

    private static boolean esUnaDosis(String t) {
        return DOSIS.matcher(t).find() && !NO_ES_UNA_DOSIS.matcher(t).find();
    }

    private static boolean esCombo(String t) {
        return t.startsWith(" combo ") || t.startsWith(" kit ") || t.contains(" + ");
    }

    private static String sinMarcasQueNombranProteina(String t) {
        String limpio = t;
        for (String marca : GarmentTaxonomy.KW_MARCA_CON_PROTEINA_EN_EL_NOMBRE) {
            if (limpio.contains(marca)) limpio = limpio.replace(marca, " ");
        }
        return limpio;
    }
}

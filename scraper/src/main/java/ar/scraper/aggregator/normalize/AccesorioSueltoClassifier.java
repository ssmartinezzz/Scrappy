package ar.scraper.aggregator.normalize;

import java.util.regex.Pattern;

final class AccesorioSueltoClassifier implements FamiliaClassifier {

    private static final Pattern MODELO_IPHONE = Pattern.compile(
        " (?:para|for|con) (?:el )?1[1-8] ?(?:pro|plus|max|mini|air)\\b| magsafe ");

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.contiene(GarmentTaxonomy.KW_CELULAR_VETO)) return "";
        if (texto.contiene(GarmentTaxonomy.KW_CABLE_MENCIONADO)) return "";
        if (texto.contiene(" iphone ")) return "Celular";
        return texto.contiene(GarmentTaxonomy.KW_FUNDA_DE_TELEFONO) && MODELO_IPHONE.matcher(texto.normalizado()).find()
            ? "Celular" : "";
    }
}

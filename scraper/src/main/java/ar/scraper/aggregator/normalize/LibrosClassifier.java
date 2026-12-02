package ar.scraper.aggregator.normalize;

import java.util.regex.Pattern;

final class LibrosClassifier implements FamiliaClassifier {

    private static final Pattern VOLUMEN_FINAL = Pattern.compile("\\s\\d{1,3}(?:\\s+-\\s+[a-z ]+)?\\s*$");

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_LIBRO_VETO_LIDER)
                || texto.contiene(GarmentTaxonomy.KW_LIBRO_VETO)) return "";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_LIBRO_LIDER)
                || texto.contiene(GarmentTaxonomy.KW_LIBRO_CALIFICADOR)
                || esSerieConVolumen(texto)) return "Libro";
        return "";
    }

    private boolean esSerieConVolumen(TextoClasificable texto) {
        return texto.contiene(GarmentTaxonomy.KW_MANGA_SERIE) && VOLUMEN_FINAL.matcher(texto.normalizado()).find();
    }
}

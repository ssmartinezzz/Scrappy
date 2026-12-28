package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoriasPartidas;

import java.util.regex.Pattern;

final class CuidadoPersonalReglas {

    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern VETO = Pattern.compile(
            "\\b(?:piedras?|crema|cera|bandas?|gel|espuma|locion|algodon|cesped|bordes?|perros?|mascotas?|descartables?|zapatillas?|remera)\\b");
    private static final Pattern EQUIPO = Pattern.compile("\\b(?:recortador(?:a)?|maquinilla|cortadora|trimmer)\\b");
    private static final Pattern REPUESTO = Pattern.compile(
            "^cuchillas?\\b.*\\b(?:afeitadoras?|oneblade|repuesto|recambio|gblade)\\b"
                    + "|\\boneblade\\b.*\\bcuchillas? (?:originales|de repuesto|de recambio)\\b");
    private static final Pattern APARATO = Pattern.compile(
            "\\b(?:afeitadoras?|depiladoras?|multigroom|oneblade|cortapelos?|cortabarba|cortacabello|quitapelusas?|kit de afeitado|kit grooming)\\b"
                    + "|\\bmaquinilla (?:braun|electrica|afeitar)\\b"
                    + "|\\brecortador(?:a)? (?:de (?:barba|pelo|cabello|vello|nariz|cejas)|corporal|multifuncion|facial|electrica|y afeitadora"
                    + "|panasonic|philips|braun|wahl|babylisspro|andis|remington|winco|masculina)\\b"
                    + "|\\btrimmer facial\\b|\\bmanscaped\\b.*\\btrimmer\\b|^cortes pelo\\b|\\bshaver trimmer\\b");
    private static final Pattern ELECTRO = Pattern.compile("^(?:(?:mini )?balanza(?!.*\\bcomercial\\b)|extractor de jugos?)\\b");

    private CuidadoPersonalReglas() {
    }

    static String clasificar(String nombre) {
        if (nombre == null) return "";
        String texto = NO_ALNUM.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll(" ").trim();
        if (VETO.matcher(texto).find()) return "";
        if (REPUESTO.matcher(texto).find() && !EQUIPO.matcher(texto).find()) return CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO;
        if (APARATO.matcher(texto).find()) return CategoriasPartidas.CUIDADO_PERSONAL;
        return ELECTRO.matcher(texto).find() ? "Pequeño Electrodoméstico" : "";
    }
}

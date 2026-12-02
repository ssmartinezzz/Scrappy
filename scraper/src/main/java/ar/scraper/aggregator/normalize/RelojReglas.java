package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.regex.Pattern;

final class RelojReglas {

    private RelojReglas() {}

    static final String MALLA = "malla";
    static final String ANALOGICO = "analógico";

    private static final String PREFIJO = "(?:(?:pack|kit|combo|set|x|de|outlet|[0-9]+) )*";

    static final String ES_MALLA = "^ " + PREFIJO + "(?:(?:malla|mallas|correa|correas|strap|straps) |pulseras? (?:[a-z0-9]+ )?para )";

    static final String ES_RELOJ_COMUN = "^(?=(?: " + PREFIJO + "(?:reloj|relojes|rejoj) |.* casio ))"
            + "(?=.* (?:casio|g shock|gshock|analogico|analogica|cuarzo|digital|gadnic|sumergible|vintage|hombre|mujer|unisex) )";

    static final String NO_ES_COMUN = " (?:smart|smartwatch|inteligente|band|gps|deportivo|running|watch|garmin|forerunner|suunto|polar|fitbit"
            + "|amazfit|huawei|xiaomi|samsung|apple|galaxy|redmi|radio|despertador|comparador|cargador|carga|programador|horario"
            + "|reparacion|perfume|clock|localizador|proyector) ";

    private static final Pattern P_MALLA = Pattern.compile(ES_MALLA);
    private static final Pattern P_COMUN = Pattern.compile(ES_RELOJ_COMUN);
    private static final Pattern P_NO_COMUN = Pattern.compile(NO_ES_COMUN);

    static boolean handles(String categoria) {
        return "Reloj".equals(categoria);
    }

    static boolean esAccesorio(TextoClasificable texto) {
        return texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_RELOJ_ACCESORIO_LIDER)
                && texto.contiene(GarmentTaxonomy.KW_RELOJ_SENAL)
                && !texto.contiene(" apple watch ");
    }

    static boolean esMalla(String nombre) {
        return P_MALLA.matcher(tokens(nombre)).find();
    }

    static String analogico(String nombre) {
        String t = tokens(nombre);
        return P_COMUN.matcher(t).find() && !P_NO_COMUN.matcher(t).find() ? ANALOGICO : "";
    }

    private static String tokens(String nombre) {
        return GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
    }
}

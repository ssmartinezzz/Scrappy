package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import org.apache.commons.lang3.StringUtils;

public final class NonTextileGuard {

    private NonTextileGuard() {}

    private static final String[] NO_TEXTIL_INICIO = {
        "ball ","palo ","stick ","raqueta","bate ","arco ",
        "red de ","valla ","cono ","bolsa deportiva","costurero",
        "guantes boxing","guantes portero","casco bici","casco skate",
        "cadena ","collar ","pulsera ","anillo ","aros ","aro ","colgante ",
        "brazalete ","tobillera joya","piercing","broche ",
        "maletin","valija","paraguas","bastón","baston ","cinturon portaherramientas",
        "crema ","locion ","loción ","gel ","shampoo","jabon ","jabón ","protector solar",
    };

    public static boolean esClaramenteNoTextil(String texto) {
        if (StringUtils.isBlank(texto)) return false;
        String lower = AccentStripper.strip(texto.toLowerCase());
        String inicio = lower.length() > 35 ? lower.substring(0, 35) : lower;
        for (String kw : NO_TEXTIL_INICIO) {
            String trimmed = kw.trim();
            if (inicio.startsWith(trimmed + " ") || inicio.equals(trimmed)
                    || inicio.contains(" " + trimmed + " ")) {
                return true;
            }
        }
        return false;
    }
}

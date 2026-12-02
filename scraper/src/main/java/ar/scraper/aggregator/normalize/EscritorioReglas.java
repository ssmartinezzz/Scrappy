package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.regex.Pattern;

/**
 * The {@code Motorizado} sub of {@code Escritorio}: only a name that says the desk has a motor. "Regulable" or "ajustable" alone
 * is height-adjustable, which a crank or a gas spring also does. V142 repeats both regexes as the same text over the same tokens
 * ({@code V142MousepadYMatAgreementTest} runs both over real names). A desk without a motor that says gamer, gaming or RGB is a
 * {@code Gamer} (V148 repeats that regex).
 */
final class EscritorioReglas {

    private EscritorioReglas() {}

    static final String MOTORIZADO = "Motorizado";

    static final String CON_MOTOR = " (?:motor|motores|motorizad[oa]s?|electric[oa]s?) ";

    static final String SIN_MOTOR = " (?:sin motor|manual(?:es)?) ";

    static final String GAMER = "Gamer";

    static final String DE_GAMING = " (?:gamer|gaming|rgb|argb|glow station|gd 160) ";

    private static final Pattern P_GAMER = Pattern.compile(DE_GAMING);
    private static final Pattern P_CON_MOTOR = Pattern.compile(CON_MOTOR);
    private static final Pattern P_SIN_MOTOR = Pattern.compile(SIN_MOTOR);

    static boolean handles(String categoria) {
        return "Escritorio".equals(categoria);
    }

    /** Motorizado when the name proves a motor, else Gamer when it says so; {@code ""} otherwise. */
    static String sub(String nombre) {
        String t = GamingReglas.tokens(" " + AccentStripper.strip(nombre.toLowerCase()) + " ");
        if (P_CON_MOTOR.matcher(t).find() && !P_SIN_MOTOR.matcher(t).find()) return MOTORIZADO;
        return P_GAMER.matcher(t).find() ? GAMER : "";
    }
}

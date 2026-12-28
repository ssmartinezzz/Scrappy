package ar.scraper.aggregator.normalize;

import java.util.regex.Pattern;

final class BebidaReglas {

    static final String CATEGORIA = "Bebida";
    static final String PROTEICAS = "Bebidas Proteicas";
    static final String ENERGIZANTES = "Energizantes";

    private static final Pattern VOLUMEN = Pattern.compile("(?<![0-9.,])[1-9][0-9]{2} ?(?:ml|cc|cm3)\\b");
    private static final Pattern TIPO = Pattern.compile("^ (?:outlet )?energizante |\\bbebida (?:energizante|proteica|deportiva|isotonica)\\b"
            + "|\\benergy drink\\b|\\benergy energizante\\b|\\benergizante\\b.*\\blata\\b|\\bprotein shake\\b|\\bstandard shake\\b"
            + "|\\bamino energy sparkling\\b");
    private static final Pattern VETO = Pattern.compile("\\b(?:en polvo|shaker|mezcladora?|vasos?|copas?|botellas?|termos?|jarras?|dispenser"
            + "|shampoo|acondicionador|crema|locion|serum|micelar)\\b");

    private BebidaReglas() {}

    static boolean esListaParaTomar(TextoClasificable texto) {
        String nombre = texto.normalizado();
        return TIPO.matcher(nombre).find() && VOLUMEN.matcher(nombre).find() && !VETO.matcher(nombre).find();
    }
}

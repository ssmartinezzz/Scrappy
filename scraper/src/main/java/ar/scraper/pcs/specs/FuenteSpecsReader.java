package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FuenteSpecsReader implements LectorDeSpecs {

    private static final Pattern WATTS = Pattern.compile("^(\\d{3,4})w$");

    @Override
    public String categoria() {
        return "Fuente";
    }

    @Override
    public TechSpecs leer(Tokens tokens) {
        return TechSpecs.builder().watts(watts(tokens)).certificacion(certificacion(tokens)).build();
    }

    private static int watts(Tokens tokens) {
        for (String t : tokens.array()) {
            Matcher m = WATTS.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        return 0;
    }

    private static Certificacion certificacion(Tokens tokens) {
        if (tokens.has("titanium")) return Certificacion.TITANIUM;
        if (tokens.has("platinum")) return Certificacion.PLATINUM;
        if (tokens.has("gold")) return Certificacion.GOLD;
        if (tokens.has("silver")) return Certificacion.SILVER;
        if (tokens.has("bronze") || tokens.has("bronce")) return Certificacion.BRONZE;
        if (tokens.has("white")) return Certificacion.WHITE;
        return Certificacion.NINGUNA;
    }
}

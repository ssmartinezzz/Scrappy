package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoCooler;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CoolerSpecsReader implements LectorDeSpecs {

    private static final String[] TOKENS_LIMPIEZA_O_PASTA = { "pasta", "grasa", "pano", "pad", "thermal" };
    private static final String[] TOKENS_LIDER_CASE_FAN = { "fan", "ventilador", "kit" };
    private static final String[] TOKENS_LIDER_ACCESORIO = { "bracket", "soporte", "controladora", "enfriador" };
    private static final String[] TOKENS_CPU = { "cpu", "procesador" };
    private static final Pattern COOLER_PARA_GABINETE = Pattern.compile("^ (?:outlet )?coolers? (?:para|p|de) (?:el )?gabinetes? ");
    private static final String[] TOKENS_LIQUIDO = { "water", "aio", "liquid", "liquida", "liquido", "watercooling", "watercooler", "coreliquid", "masterliquid" };
    private static final String[] TOKENS_RADIADOR = { "240mm", "280mm", "360mm", "420mm" };
    private static final Pattern RADIADOR = Pattern.compile("^(\\d{3})mm$");
    private static final String[] TOKENS_LIQUIDO_SERIE = { "ryuo", "ryujin" };
    private static final String[] TOKENS_RADIADOR_BARE = { "240", "280", "360", "420" };

    private static final String[] FRASES_DOBLE_TORRE = {
        "dark rock pro", "dark rock elite", "peerless assassin",
        "frozn a620", "frozn a610", "hyper 612", "astria 600",
        "phantom spirit", "dual tower", "doble torre", "dual fan"
    };
    private static final String[] TOKENS_DOBLE_TORRE = { "assassin", "dt621", "ak620" };
    private static final String[] SUBFRASES_DOBLE_TORRE = { "nh-d15" };

    private static final String[] FRASES_TORRE = {
        "hyper 212", "frozn a410", "pure rock", "dark rock 5", "astria 400",
        "v4 alpha", "maestro plus", "corefrozr", "gamma 500", "sigma 540",
        "ice burg", "air frost 4", "rave 3"
    };
    private static final String[] TOKENS_TORRE = { "ak400", "ux500" };
    private static final String[] SUBFRASES_TORRE = { "se-214", "lc-x1210", "lc-ap600" };

    private static final Pattern HEATPIPE_HDP = Pattern.compile("^(\\d{1,2})hdp$");
    private static final Pattern HEATPIPE_H = Pattern.compile("^(\\d{1,2})h$");
    private static final Pattern HEATPIPE_PALABRA = Pattern.compile(" (\\d{1,2}) heatpipes? ");

    @Override
    public String categoria() {
        return "Cooler";
    }

    @Override
    public TechSpecs leer(Tokens tokens) {
        return TechSpecs.builder()
                .socketsSoportados(socketsSoportados(tokens))
                .tipoCooler(tipoCooler(tokens))
                .radiadorMm(radiadorMm(tokens))
                .claseDisipador(claseDisipador(tokens))
                .heatpipes(heatpipes(tokens))
                .build();
    }

    private static List<String> socketsSoportados(Tokens tokens) {
        List<String> sockets = new ArrayList<>();
        if (tokens.has("am4")) sockets.add("AM4");
        if (tokens.has("am5")) sockets.add("AM5");
        if (tokens.has("am3")) sockets.add("AM3");
        if (tokens.has("lga1700") || tokens.has("1700")) sockets.add("LGA1700");
        if (tokens.has("lga1851") || tokens.has("1851")) sockets.add("LGA1851");
        if (tokens.has("lga1200") || tokens.has("1200")) sockets.add("LGA1200");
        if (tokens.has("lga1151") || tokens.has("1151") || tokens.has("115x")) sockets.add("LGA1151");
        return List.copyOf(sockets);
    }

    private static TipoCooler tipoCooler(Tokens tokens) {
        if (tieneAlguno(tokens, TOKENS_LIMPIEZA_O_PASTA)) return TipoCooler.DESCONOCIDO;
        if (esLiderAccesorio(tokens)) return TipoCooler.DESCONOCIDO;
        if (COOLER_PARA_GABINETE.matcher(tokens.padded()).find()) return TipoCooler.DESCONOCIDO;
        if (esLiderCaseFan(tokens) && !tieneAlguno(tokens, TOKENS_CPU)) return TipoCooler.DESCONOCIDO;
        if (esLiquido(tokens)) return TipoCooler.LIQUIDO;
        if (tokens.has("cooler") || tokens.has("disipador")) return TipoCooler.AIRE;
        return TipoCooler.DESCONOCIDO;
    }

    private static boolean esLiderAccesorio(Tokens tokens) {
        String[] arr = tokens.array();
        int i = (arr.length > 0 && arr[0].equals("outlet")) ? 1 : 0;
        return arr.length > i && tieneAlguno(arr[i], TOKENS_LIDER_ACCESORIO);
    }

    private static boolean esLiderCaseFan(Tokens tokens) {
        String[] arr = tokens.array();
        int i = (arr.length > 0 && arr[0].equals("outlet")) ? 1 : 0;
        if (arr.length <= i) return false;
        if (tieneAlguno(arr[i], TOKENS_LIDER_CASE_FAN)) return true;
        return arr[i].equals("cooler") && arr.length > i + 1
                && tieneAlguno(arr[i + 1], TOKENS_LIDER_CASE_FAN);
    }

    private static boolean esLiquido(Tokens tokens) {
        if (tieneAlguno(tokens, TOKENS_LIQUIDO)) return true;
        if (tokens.has("cooler") && tieneAlguno(tokens, TOKENS_RADIADOR)) return true;
        if (tieneAlguno(tokens, TOKENS_LIQUIDO_SERIE)) return true;
        return tokens.has("lc") && tieneAlguno(tokens, TOKENS_RADIADOR_BARE);
    }

    private static boolean tieneAlguno(Tokens tokens, String[] candidatos) {
        for (String c : candidatos) if (tokens.has(c)) return true;
        return false;
    }

    private static boolean tieneAlguno(String valor, String[] candidatos) {
        for (String c : candidatos) if (valor.equals(c)) return true;
        return false;
    }

    private static int radiadorMm(Tokens tokens) {
        if (tipoCooler(tokens) != TipoCooler.LIQUIDO) return 0;
        for (String t : tokens.array()) {
            Matcher m = RADIADOR.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        for (String t : tokens.array()) {
            if (tieneAlguno(t, TOKENS_RADIADOR_BARE)) return Integer.parseInt(t);
        }
        return 0;
    }

    private static ClaseDisipador claseDisipador(Tokens tokens) {
        if (tipoCooler(tokens) != TipoCooler.AIRE) return ClaseDisipador.DESCONOCIDA;
        if (contieneFrase(tokens, FRASES_DOBLE_TORRE) || tieneAlguno(tokens, TOKENS_DOBLE_TORRE)
                || contieneSubfrase(tokens, SUBFRASES_DOBLE_TORRE))
            return ClaseDisipador.DOBLE_TORRE;
        if (contieneFrase(tokens, FRASES_TORRE) || tieneAlguno(tokens, TOKENS_TORRE)
                || contieneSubfrase(tokens, SUBFRASES_TORRE))
            return ClaseDisipador.TORRE;
        return ClaseDisipador.DESCONOCIDA;
    }

    private static int heatpipes(Tokens tokens) {
        if (tipoCooler(tokens) != TipoCooler.AIRE) return 0;
        for (String t : tokens.array()) {
            Matcher m = HEATPIPE_HDP.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        for (String t : tokens.array()) {
            Matcher m = HEATPIPE_H.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        Matcher m = HEATPIPE_PALABRA.matcher(tokens.padded());
        if (m.find()) return Integer.parseInt(m.group(1));
        return 0;
    }

    private static boolean contieneFrase(Tokens tokens, String[] frases) {
        String p = tokens.padded();
        for (String f : frases) if (p.contains(" " + f + " ")) return true;
        return false;
    }

    private static boolean contieneSubfrase(Tokens tokens, String[] subfrases) {
        String o = " " + tokens.original();
        for (String f : subfrases) if (o.contains(f)) return true;
        return false;
    }
}

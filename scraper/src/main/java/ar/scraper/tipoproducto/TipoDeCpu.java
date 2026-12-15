package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeCpu extends ResolutorPorModelo {

    private static final Pattern RYZEN = Pattern.compile(
            "ryzen\\s?([3579])\\s?(?:pro\\s)?(\\d{4,5}(?:\\s?x3d(?:\\s?2)?|[a-z]{0,2}))(?![a-z0-9])");
    private static final Pattern ULTRA = Pattern.compile(
            "(?:ultra\\s?([3579])|i([3579])\\s?ultra)\\s?(\\d{3}[a-z]{0,2})(?![a-z0-9])(\\s?plus)?");
    private static final Pattern INTEL = Pattern.compile("(?<![a-z0-9])i([3579])[\\s-]*(\\d{4,5}[a-z]{0,2})(?![a-z0-9])");
    private static final Pattern BANDEJA = Pattern.compile("(?<![a-z0-9])(tray|oem|bulk|mpk)(?![a-z0-9])|s/caja|sin caja");
    private static final Pattern CON_COOLER = Pattern.compile("c/\\s?cooler|con cooler|c/\\s?disipador|wraith");
    private static final Pattern SIN_COOLER = Pattern.compile(
            "s/\\s?cooler|sin cooler|no incluye cooler|s/\\s?disipador|sin disipador");
    private static final Set<String> RUIDO = palabras("");
    private static final Set<String> EXCLUIDAS = palabras("outlet usado notebook laptop");

    public TipoDeCpu() {
        super("CPU");
    }

    @Override
    protected Set<String> ruido() {
        return RUIDO;
    }

    @Override
    protected Set<String> excluidas() {
        return EXCLUIDAS;
    }

    @Override
    protected Optional<String> marca(NombreNormalizado n) {
        return chip(n).map(c -> c.startsWith("ryzen") ? "amd" : "intel");
    }

    @Override
    protected SortedSet<String> modelo(NombreNormalizado n) {
        SortedSet<String> modelo = new TreeSet<>();
        chip(n).ifPresent(modelo::add);
        return modelo;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        String texto = n.texto();
        String bandeja = BANDEJA.matcher(texto).find() ? "bandeja" : "";
        String cooler = "";
        if (CON_COOLER.matcher(texto).find()) cooler = "con-cooler";
        else if (SIN_COOLER.matcher(texto).find()) cooler = "sin-cooler";
        return Optional.of(List.of(bandeja, cooler));
    }

    private static Optional<String> chip(NombreNormalizado n) {
        Set<String> chips = new TreeSet<>();
        String texto = n.texto();
        Matcher ryzen = RYZEN.matcher(texto);
        while (ryzen.find()) {
            String pro = texto.substring(ryzen.start(), ryzen.end()).contains(" pro ") ? "pro" : "";
            chips.add("ryzen" + ryzen.group(1) + pro + "-" + ryzen.group(2).replace(" ", ""));
        }
        Matcher ultra = ULTRA.matcher(texto);
        while (ultra.find()) {
            String serie = ultra.group(1) != null ? ultra.group(1) : ultra.group(2);
            chips.add("ultra" + serie + "-" + ultra.group(3) + (ultra.group(4) != null ? "plus" : ""));
        }
        Matcher intel = INTEL.matcher(texto);
        while (intel.find()) chips.add("i" + intel.group(1) + "-" + intel.group(2));
        return chips.size() == 1 ? Optional.of(chips.iterator().next()) : Optional.empty();
    }
}

package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RamSpecsReader implements LectorDeSpecs {

    private static final Pattern DDR = Pattern.compile(" dd+r([2345]) ");
    private static final Pattern GB_MULTIPLIER = Pattern.compile("^(\\d+)x(\\d+)gb$");

    private static final Pattern MHZ_ATTACHED = Pattern.compile("^(\\d{3,5})mhz$");
    private static final Pattern DIGITS_3_5 = Pattern.compile("^\\d{3,5}$");
    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");
    private static final Pattern CL_ATTACHED = Pattern.compile("^cl?(\\d{2})$");
    private static final Pattern DIGITS_2 = Pattern.compile("^\\d{2}$");

    private static final Set<Integer> VELOCIDADES_DDR = Set.of(
            1600, 1866, 2133, 2400, 2666, 2800, 3000, 3200, 3600, 4000, 4266, 4400,
            4800, 5200, 5600, 6000, 6400, 6800, 7200, 7600, 8000);

    @Override
    public String categoria() {
        return "RAM";
    }

    @Override
    public TechSpecs leer(Tokens tokens) {
        return TechSpecs.builder()
                .ddr(ddr(tokens))
                .capacidadGb(capacidadGb(tokens))
                .tipoMemoria(tipoMemoria(tokens))
                .velocidadMhz(velocidadMhz(tokens))
                .modulos(modulos(tokens))
                .latenciaCl(latenciaCl(tokens))
                .build();
    }

    private static String ddr(Tokens tokens) {
        Matcher m = DDR.matcher(tokens.padded());
        return m.find() ? "DDR" + m.group(1) : "";
    }

    private static int capacidadGb(Tokens tokens) {
        var suelto = tokens.gbSuelto();
        if (suelto.isPresent()) return suelto.getAsInt();
        for (String t : tokens.array()) {
            Matcher m = GB_MULTIPLIER.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1)) * Integer.parseInt(m.group(2));
        }
        return 0;
    }

    private static String tipoMemoria(Tokens tokens) {
        return tokens.has("sodimm") ? "SODIMM" : "DIMM";
    }

    private static int modulos(Tokens tokens) {
        for (String t : tokens.array()) {
            Matcher m = GB_MULTIPLIER.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        return 0;
    }

    private static int latenciaCl(Tokens tokens) {
        String[] arr = tokens.array();
        for (int i = 0; i < arr.length; i++) {
            Matcher m = CL_ATTACHED.matcher(arr[i]);
            if (m.matches()) return Integer.parseInt(m.group(1));
            if (arr[i].equals("cl") && i + 1 < arr.length && DIGITS_2.matcher(arr[i + 1]).matches()) {
                return Integer.parseInt(arr[i + 1]);
            }
        }
        return 0;
    }

    private static int velocidadMhz(Tokens tokens) {
        String[] arr = tokens.array();

        for (String t : arr) {
            Matcher m = MHZ_ATTACHED.matcher(t);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }

        for (int i = 0; i < arr.length - 1; i++) {
            if (DIGITS_3_5.matcher(arr[i]).matches() && arr[i + 1].equals("mhz")) {
                return Integer.parseInt(arr[i]);
            }
        }

        if (!ddr(tokens).isEmpty()) {
            for (String t : arr) {
                if (DIGITS_ONLY.matcher(t).matches()) {
                    int n = Integer.parseInt(t);
                    if (VELOCIDADES_DDR.contains(n)) return n;
                }
            }
        }

        return 0;
    }
}

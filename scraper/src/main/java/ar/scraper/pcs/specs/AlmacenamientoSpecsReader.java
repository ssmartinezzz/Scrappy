package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AlmacenamientoSpecsReader implements LectorDeSpecs {

    private static final Pattern CAPACIDAD = Pattern.compile("^(\\d+)(gb|tb)$");

    private static final Pattern CAPACIDAD_DECIMAL_TB = Pattern.compile("(\\d+)\\.(\\d+)\\s*tb\\b");

    @Override
    public String categoria() {
        return "Almacenamiento";
    }

    @Override
    public TechSpecs leer(Tokens tokens) {
        return TechSpecs.builder().capacidadGb(capacidadGb(tokens)).tipoAlmacenamiento(tipo(tokens)).build();
    }

    private static boolean esExterno(Tokens tokens) {
        return tokens.has("externo") || tokens.has("externa");
    }

    private static TipoAlmacenamiento tipo(Tokens tokens) {
        if (esExterno(tokens) || tokens.has("sas")) return TipoAlmacenamiento.DESCONOCIDO;
        if (tokens.has("nvme") || tieneM2(tokens)) return TipoAlmacenamiento.NVME;
        if (tokens.has("ssd")) return TipoAlmacenamiento.SSD;
        if (tokens.has("hdd")) return TipoAlmacenamiento.HDD;
        String padded = tokens.padded();
        if (padded.contains(" disco solido ")) return TipoAlmacenamiento.SSD;
        if (padded.contains(" disco duro ") || padded.contains(" disco rigido ")) return TipoAlmacenamiento.HDD;
        return TipoAlmacenamiento.DESCONOCIDO;
    }

    private static boolean tieneM2(Tokens tokens) {
        String[] arr = tokens.array();
        for (int i = 0; i < arr.length - 1; i++) {
            if (arr[i].equals("m") && arr[i + 1].equals("2")) return true;
        }
        return false;
    }

    private static int capacidadGb(Tokens tokens) {
        Matcher decimal = CAPACIDAD_DECIMAL_TB.matcher(tokens.original());
        if (decimal.find()) {
            double tb = Double.parseDouble(decimal.group(1) + "." + decimal.group(2));
            return (int) Math.round(tb * 1024);
        }
        for (String t : tokens.array()) {
            Matcher m = CAPACIDAD.matcher(t);
            if (m.matches()) {
                int n = Integer.parseInt(m.group(1));
                return m.group(2).equals("tb") ? n * 1024 : n;
            }
        }
        return 0;
    }
}

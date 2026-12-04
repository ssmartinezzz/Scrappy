package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public final class SupplementSizeParser {

    private SupplementSizeParser() {}

    public record Tamano(FamiliaDeTamanio familia, double magnitud) {
        public static final Tamano DESCONOCIDO = new Tamano(FamiliaDeTamanio.DESCONOCIDA, 0.0);

        public boolean conocido() { return familia.conocida(); }
    }

    private static final Map<String, Double> FACTOR_MASA = Map.ofEntries(
            Map.entry("kilogramos", 1000.0), Map.entry("kilogramo", 1000.0),
            Map.entry("kilos", 1000.0), Map.entry("kilo", 1000.0), Map.entry("kg", 1000.0),
            Map.entry("gramos", 1.0), Map.entry("gramo", 1.0),
            Map.entry("grs", 1.0), Map.entry("gr", 1.0), Map.entry("g", 1.0),
            Map.entry("libras", 453.592), Map.entry("libra", 453.592),
            Map.entry("lbs", 453.592), Map.entry("lb", 453.592),
            Map.entry("onzas", 28.3495), Map.entry("onza", 28.3495), Map.entry("oz", 28.3495));

    private static final java.util.Set<String> UNIDADES_DOSIS = java.util.Set.of("mg");

    private static final Map<String, Double> FACTOR_VOLUMEN = Map.of(
            "litros", 1000.0, "litro", 1000.0, "lts", 1000.0, "lt", 1000.0, "l", 1000.0,
            "ml", 1.0, "cc", 1.0);

    private static final java.util.Set<String> UNIDADES_CONTEO = java.util.Set.of(
            "capsulas", "capsula", "caps", "cap",
            "comprimidos", "comprimido", "tabletas", "tableta", "tabs", "tab",
            "softgels", "softgel", "perlas", "perla",
            "sobres", "sobre", "sachets", "sachet",
            "porciones", "porcion", "servicios", "servicio", "servings", "serving",
            "unidades", "unidad", "barras", "barra");

    private static final Pattern MEDIDA = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*("
            + "kilogramos|kilogramo|kilos|kilo|kg|gramos|gramo|grs|gr|mg|g"
            + "|libras|libra|lbs|lb|onzas|onza|oz"
            + "|litros|litro|lts|lt|ml|cc|l"
            + "|capsulas|capsula|caps|cap|comprimidos|comprimido|tabletas|tableta|tabs|tab"
            + "|softgels|softgel|perlas|perla|sobres|sobre|sachets|sachet"
            + "|porciones|porcion|servicios|servicio|servings|serving"
            + "|unidades|unidad|barras|barra"
            + ")\\b");

    public static Tamano parse(String nombre) {
        if (StringUtils.isBlank(nombre)) return Tamano.DESCONOCIDO;

        String n = AccentStripper.strip(nombre.toLowerCase());
        double masa = 0.0, volumen = 0.0, conteo = 0.0;

        Matcher m = MEDIDA.matcher(n);
        while (m.find()) {
            Double valor = parseNumero(m.group(1));
            if (valor == null) continue;
            String unidad = m.group(2);
            if (UNIDADES_DOSIS.contains(unidad)) continue;

            Double factorMasa = FACTOR_MASA.get(unidad);
            if (factorMasa != null) {
                masa = Math.max(masa, valor * factorMasa);
                continue;
            }
            Double factorVolumen = FACTOR_VOLUMEN.get(unidad);
            if (factorVolumen != null) {
                volumen = Math.max(volumen, valor * factorVolumen);
                continue;
            }
            if (UNIDADES_CONTEO.contains(unidad)) {
                conteo = Math.max(conteo, valor);
            }
        }

        if (conteo  > 0) return new Tamano(FamiliaDeTamanio.CONTEO,  conteo);
        if (masa    > 0) return new Tamano(FamiliaDeTamanio.MASA,    masa);
        if (volumen > 0) return new Tamano(FamiliaDeTamanio.VOLUMEN, volumen);
        return Tamano.DESCONOCIDO;
    }

    private static Double parseNumero(String raw) {
        String s = raw.replace(',', '.');
        int punto = s.indexOf('.');
        if (punto >= 0) {
            String entera = s.substring(0, punto);
            String resto  = s.substring(punto + 1);
            if (resto.length() == 3 && !entera.equals("0")) {
                s = entera + resto;
            }
        }
        try {
            return Double.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

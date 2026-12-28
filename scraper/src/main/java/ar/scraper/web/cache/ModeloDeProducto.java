package ar.scraper.web.cache;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.Product;
import ar.scraper.tipoproducto.NombreNormalizado;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class ModeloDeProducto {

    private static final Set<String> RUBROS = Set.of("hogar", "construccion", "electrodomesticos");
    private static final Pattern SEPARADOR = Pattern.compile("[^a-z0-9.,]+|(?<![0-9])[.,]|[.,](?![0-9])");
    private static final Set<String> COLORES = NombreNormalizado.colores();
    private static final Set<String> ACABADOS = Set.of(
            "nebraska", "venezia", "wengue", "roble", "nogal", "caoba", "cedro", "chocolate", "hormigon", "tabaco", "carvalho", "amendoa",
            "haya", "teka", "teca", "miel", "rustic", "rustico", "castano", "peral", "cromo", "cromado", "cromada", "tostado", "aqua",
            "cobre", "fresno", "olmo", "sahara", "lino", "grafito", "venecia", "bambu", "grei", "tissa", "malta", "avellana", "jacaranda");
    private static final Pattern CODIGO = Pattern.compile("\\d{4,}|(?=[a-z0-9]*[a-z])(?=(?:[a-z]*\\d){2})[a-z0-9]+");
    private static final Pattern MEDIDA = Pattern.compile(
            "r\\d+|\\d+(?:x\\d+)+[a-z]*|\\d+(?:cm|mm|mts?|m|l|lt|lts|litros?|kg|kgs|gr?|grs|w|v|hz|cc|ml|gb|tb|p|a|ah|mah|btu|hp|hs|rpm|k|u|un|uni|unidades|pcs|pzas)"
                    + "|\\d{2,3}[a-z]");

    private ModeloDeProducto() {
    }

    static String clave(Product p) {
        if (p.rubro() == null || !RUBROS.contains(p.rubro())) return StringUtils.trimToNull(p.url());
        List<String> palabras = new ArrayList<>();
        for (String w : SEPARADOR.split(AccentStripper.strip(StringUtils.defaultString(p.nombre()).toLowerCase(Locale.ROOT)))) {
            if (!w.isEmpty() && !COLORES.contains(w) && !ACABADOS.contains(w)) palabras.add(w);
        }
        boolean conCodigo = false;
        while (palabras.size() > 1 && esCodigo(palabras.get(palabras.size() - 1))) {
            palabras.remove(palabras.size() - 1);
            conCodigo = true;
        }
        if (palabras.isEmpty()) return StringUtils.trimToNull(p.url());
        return String.join(" ", StringUtils.defaultString(p.sitio()), StringUtils.defaultString(p.marca()).toLowerCase(Locale.ROOT),
                String.join(" ", palabras), conCodigo ? String.valueOf(p.precio()) : "");
    }

    private static boolean esCodigo(String palabra) {
        return CODIGO.matcher(palabra).matches() && !MEDIDA.matcher(palabra).matches();
    }
}

package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class TipoDeCalzado extends ResolutorPorModelo {

    private static final String BOTINES = "Botines";
    private static final String JORDAN = "jordan";
    private static final String INFANTIL = "infantil";
    private static final String UNISEX = "unisex";
    private static final Pattern SEPARADOR = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DECIMAL_NULO = Pattern.compile("(?<![0-9])(\\d{1,2})[.,]0(?![0-9])");
    private static final Pattern DECIMAL = Pattern.compile("(\\d)[.,](\\d)");
    private static final Pattern APOSTROFO = Pattern.compile("(?<=[a-z0-9])['\u2019](?=[a-z0-9])");
    private static final Set<String> RUIDO = palabras(
            "zapatilla zapatillas botin botines bota botas borcego borcegos calzado tapones futbol campo cesped sintetico sintetica "
                    + "artificial pasto multitapon cancha cubierta futsal sala indoor fg ag mg tf tt ic sg hombre hombres mujer "
                    + "mujeres dama damas nino ninos nina ninas infantil infantiles unisex jr junior kids kid k bebe adulto w m men "
                    + "women running entrenamiento training urbana urbanas casual deportiva deportivas tenis padel basquet "
                    + "basket voley handball hockey rugby trekking outdoor golf ciclismo skate moda cuero gamuza lona textil "
                    + "velcro cordon cordones eva goma caucho se amer talle adp wns nb");
    private static final Set<String> EXCLUIDAS = palabras("campera remera medias media short buzo plantilla plantillas outlet usado combo pack");
    private static final Set<String> NINEZ = palabras("nino ninos nina ninas infantil infantiles jr junior kids kid bebe");
    private static final Map<String, String> SUELAS = Map.ofEntries(
            Map.entry("fg", "fg"), Map.entry("mg", "fg"), Map.entry("ag", "fg"), Map.entry("campo", "fg"),
            Map.entry("sg", "sg"), Map.entry("tf", "tf"), Map.entry("tt", "tf"), Map.entry("sintetico", "tf"),
            Map.entry("artificial", "tf"), Map.entry("multitapon", "tf"), Map.entry("ic", "ic"), Map.entry("futsal", "ic"),
            Map.entry("sala", "ic"), Map.entry("indoor", "ic"), Map.entry("cubierta", "ic"));

    public TipoDeCalzado() {
        super("Zapatilla", BOTINES, "Borcego");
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
    protected Optional<String> marca(Product p, NombreNormalizado n) {
        return n.tiene(JORDAN) ? Optional.of(JORDAN) : MarcaPropia.de(p.marca());
    }

    @Override
    protected SortedSet<String> modelo(Product p, NombreNormalizado n) {
        Set<String> marca = MarcaPropia.palabras(p.marca());
        SortedSet<String> modelo = new TreeSet<>();
        String texto = APOSTROFO.matcher(n.texto()).replaceAll("");
        texto = DECIMAL.matcher(DECIMAL_NULO.matcher(texto).replaceAll("$1")).replaceAll("$1p$2");
        for (String w : SEPARADOR.split(texto)) {
            boolean deLaMarca = marca.contains(w) || w.equals(JORDAN) || w.equals("nike");
            if (!w.isEmpty() && !deLaMarca && !descarta(w) && !NombreNormalizado.esRelleno(w)) modelo.add(w);
        }
        return modelo;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        String genero = n.tieneAlguna(NINEZ) ? INFANTIL : genero(p);
        if (!BOTINES.equals(p.categoria())) return Optional.of(List.of(genero));
        String suela = suela(n.palabras());
        return Optional.of(List.of(genero, suela.isEmpty() ? suela(palabrasDe(p.subCategoria())) : suela));
    }

    private static String genero(Product p) {
        String genero = StringUtils.defaultString(p.genero()).toLowerCase(Locale.ROOT);
        return genero.equals(UNISEX) ? "" : genero;
    }

    private static List<String> palabrasDe(String subCategoria) {
        return NombreNormalizado.de(StringUtils.defaultString(subCategoria)).palabras();
    }

    private static String suela(List<String> palabras) {
        Set<String> declaradas = new TreeSet<>();
        for (String w : palabras) {
            if (SUELAS.containsKey(w)) declaradas.add(SUELAS.get(w));
        }
        return declaradas.size() == 1 ? declaradas.iterator().next() : "";
    }
}

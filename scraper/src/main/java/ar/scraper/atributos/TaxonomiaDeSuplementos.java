package ar.scraper.atributos;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.model.atributos.AtributosSuplemento;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TaxonomiaDeSuplementos {

    private TaxonomiaDeSuplementos() {
    }

    private static final Pattern NO_ALFANUMERICO = Pattern.compile("[^a-z0-9]+");

    static final String PROTEINA_EN_POLVO = "Proteína en Polvo";
    static final String PROTEINA_VEGANA = "Proteína Vegana";
    static final String GAINER = "Gainer";
    static final String BEBIDA_PROTEICA = "Bebida Proteica";
    static final String CREATINA = "Creatina";
    static final String OXIDO_NITRICO = "Óxido Nítrico";
    static final String TESTOSTERONA_Y_ZMA = "Testosterona y ZMA";
    static final String BETA_ALANINA = "Beta Alanina";
    static final String PRE_WORKOUT = "Pre-Workout";
    static final String GELES = "Geles";
    static final String CAFEINA = "Cafeína";
    static final String CARBOHIDRATOS = "Carbohidratos";
    static final String BCAA = "BCAA";
    static final String MAGNESIO = "Magnesio";
    static final String HIDRATACION = "Hidratación";
    static final String GLUTAMINA = "Glutamina";
    static final String DESCANSO = "Descanso";
    static final String QUEMADOR = "Quemador";
    static final String CARNITINA = "Carnitina";
    static final String COLAGENO = "Colágeno";
    static final String OMEGA_3 = "Omega 3";
    static final String ANTIOXIDANTES = "Antioxidantes";
    static final String COMPLEJO_B = "Complejo B";
    static final String VITAMINA_D = "Vitamina D";
    static final String VITAMINA_C = "Vitamina C";
    static final String MULTIVITAMINICO = "Multivitamínico";
    static final String DIGESTION = "Digestión";
    static final String FOCO = "Foco";
    static final String ZINC = "Zinc";
    static final String BARRA_PROTEICA = "Barra Proteica";
    static final String ALFAJOR_PROTEICO = "Alfajor Proteico";
    static final String CUPCAKES_Y_BUDINES = "Cupcakes y Budines";
    static final String COOKIES_PROTEICAS = "Cookies Proteicas";
    static final String OMELETTE_PROTEICO = "Omelette Proteico";
    static final String FRUTOS_SECOS = "Frutos Secos";
    static final String PASTA_DE_MANI = "Pasta de Maní";
    static final String MIEL_ENDULZANTE = "Miel / Endulzante";
    static final String SALSAS_Y_ADEREZOS = "Salsas y Aderezos";
    static final String MAPLE_SIROPE = "Maple / Sirope";
    static final String MERMELADA_DULCE = "Mermelada / Dulce";
    static final String PANCAKE_WAFFLE = "Pancake / Waffle";
    static final String FIDEOS_ARROZ = "Fideos / Arroz";
    static final String HARINAS_Y_GRANOLA = "Harinas y Granola";

    public record SubtipoSuplemento(String tipo, String grupo) {
    }

    public static final List<SubtipoSuplemento> SUPLEMENTO_SUBTIPOS = Stream.of(
            grupo("Proteína", PROTEINA_EN_POLVO, PROTEINA_VEGANA, GAINER, BEBIDA_PROTEICA),
            grupo("Fuerza", CREATINA, OXIDO_NITRICO, TESTOSTERONA_Y_ZMA, BETA_ALANINA),
            grupo("Energía", PRE_WORKOUT, GELES, CAFEINA, CARBOHIDRATOS),
            grupo("Recuperación", BCAA, MAGNESIO, HIDRATACION, GLUTAMINA, DESCANSO),
            grupo("Definición", QUEMADOR, CARNITINA),
            grupo("Salud", COLAGENO, OMEGA_3, ANTIOXIDANTES, COMPLEJO_B, VITAMINA_D, VITAMINA_C,
                    MULTIVITAMINICO, DIGESTION, FOCO, ZINC),
            grupo("Snacks", BARRA_PROTEICA, ALFAJOR_PROTEICO, CUPCAKES_Y_BUDINES, COOKIES_PROTEICAS,
                    OMELETTE_PROTEICO, FRUTOS_SECOS),
            grupo("Siropes y untables", PASTA_DE_MANI, MIEL_ENDULZANTE, SALSAS_Y_ADEREZOS, MAPLE_SIROPE,
                    MERMELADA_DULCE),
            grupo("Cocina", PANCAKE_WAFFLE, FIDEOS_ARROZ, HARINAS_Y_GRANOLA))
            .flatMap(List::stream)
            .toList();

    public static final Set<String> TIPOS_COMBO_OUTFIT = Set.of(
            PROTEINA_EN_POLVO, BARRA_PROTEICA, PANCAKE_WAFFLE, CREATINA, BCAA, PRE_WORKOUT, GAINER, COLAGENO,
            QUEMADOR, VITAMINA_C, MULTIVITAMINICO, VITAMINA_D, OMEGA_3, COMPLEJO_B, ZINC, MAGNESIO, MAPLE_SIROPE);

    public static final Set<String> CATEGORIAS_SUPLEMENTO = AtributosSuplemento.CATEGORIAS;

    private static List<SubtipoSuplemento> grupo(String grupo, String... tipos) {
        return Arrays.stream(tipos).map(tipo -> new SubtipoSuplemento(tipo, grupo)).toList();
    }

    public static String normalizar(String s) {
        String base = AccentStripper.strip(s.toLowerCase());
        return " " + NO_ALFANUMERICO.matcher(base).replaceAll(" ").trim() + " ";
    }

    public static String clasificar(String nombre, String categoria, String rubro) {
        if (StringUtils.isBlank(nombre) || !AtributosSuplemento.aplicaA(categoria, rubro)) return "";
        return ReglasDeSuplementos.decidir(nombre, categoria);
    }

    public static Set<String> subtipos() {
        return SUPLEMENTO_SUBTIPOS.stream().map(SubtipoSuplemento::tipo)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}

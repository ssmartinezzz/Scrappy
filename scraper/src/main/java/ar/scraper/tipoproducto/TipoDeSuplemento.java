package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeSuplemento extends ResolutorPorModelo {

    private static final double TOLERANCIA = 0.03;
    private static final Pattern PACK = Pattern.compile(
            "(?<![a-z0-9])(?:caja|pack|x)\\s?(?:de\\s|por\\s|x\\s?)*(\\d{1,3})(?![a-z0-9.,])"
                    + "|(?<![a-z0-9.,])(\\d{1,3})\\s?(?:u|un|uni|unid|unids|unidad|unidades|barras|sobres|sachets|comp|tabs|tabletas)(?![a-z0-9])");
    private static final Pattern TRUE_MADE = Pattern.compile("(?<![a-z0-9])true made(?![a-z0-9])");
    private static final Pattern UNO = Pattern.compile("0*1(?:p\\d)?");
    private static final Set<String> PARTES_DE_TRUE_MADE = Set.of("true", "made");
    private static final Set<String> RUIDO = palabras(
            "suplemento suplementos dietario alimento polvo en pote sachet sachets doypack doy zipper bolsa caja pack x sabor sabores "
                    + "segun stock neutro sin tacc gluten libre apto vegano vegana proteina proteinas proteico proteica protein proteins "
                    + "monohidrato monohidratada monohid monohydrate pura puro 100 premium alta calidad pureza micronizada micronizado "
                    + "micronized servicios serv porciones dosis unidades unidad unid uni u un barra barras bar masa muscular energia "
                    + "aminoacidos aminoacido aminos ramificados sport sports nutrition nutricion labs lab suero leche capsulas caps comp comprimidos "
                    + "tabs tabletas sobres chocolate vainilla frutilla banana coco cookies cookie cream limon lemon lemonade fruit "
                    + "punch pink orange naranja uva grape manzana apple watermelon sandia dulce double rich strawberry strawberries "
                    + "vanilla ice blue raspberry frambuesa frutos rojos mango cafe coffee mocha menta mint caramel caramelo "
                    + "white malt original descenso peso para de del por con importado importada eeuu usa");
    private static final Set<String> EXCLUIDAS = palabras("combo outlet shaker vaso kit vto usado promo");
    private static final Map<String, String> SINONIMOS = Map.ofEntries(
            Map.entry("creatine", "creatina"), Map.entry("glutamine", "glutamina"), Map.entry("caffeine", "cafeina"),
            Map.entry("collagen", "colageno"), Map.entry("magnesium", "magnesio"), Map.entry("isolate", "iso"),
            Map.entry("isolated", "iso"), Map.entry("isolada", "iso"), Map.entry("aislada", "iso"),
            Map.entry("hydrolized", "hidrolizado"), Map.entry("hydrolyzed", "hidrolizado"), Map.entry("hidrolizada", "hidrolizado"),
            Map.entry("citrate", "citrato"), Map.entry("vitamin", "vitamina"), Map.entry("vitaminas", "vitamina"),
            Map.entry("pancakes", "pancake"), Map.entry("salados", "salado"), Map.entry("lbs", "lb"));

    public TipoDeSuplemento() {
        super("Proteína", "Proteína Isolada", "Proteína Vegetal", "Creatina", "BCAA", "Suplemento", "Vitaminas", "Magnesio",
                "Colágeno", "Pre-Workout", "Quemadores", "Gainer", "Barra Proteica", "Snack Proteico", "Pancake Proteico");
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
    protected boolean exigeModelo() {
        return false;
    }

    @Override
    protected Optional<String> marca(Product p, NombreNormalizado n) {
        return MarcaPropia.de(p.marca());
    }

    @Override
    protected SortedSet<String> modelo(Product p, NombreNormalizado n) {
        Set<String> marca = MarcaPropia.palabras(p.marca());
        SortedSet<String> modelo = new TreeSet<>();
        for (String w : n.residuo(x -> descarta(x) || marca.contains(x), false)) modelo.add(SINONIMOS.getOrDefault(w, w));
        if (TRUE_MADE.matcher(n.texto()).find()) {
            modelo.removeAll(PARTES_DE_TRUE_MADE);
            modelo.add("truemade");
        }
        if (modelo.size() > 1) MarcaPropia.de(p.categoria()).ifPresent(modelo::remove);
        return modelo;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        Optional<String> peso = peso(n);
        if (peso.isEmpty()) return Optional.empty();
        String unidades = unidades(p, n);
        String volumen = n.medida("vol").isEmpty() ? "" : Math.round(n.medida("vol").get(0)) + "ml";
        if (peso.get().isEmpty() && unidades.isEmpty() && volumen.isEmpty()) return Optional.empty();
        if (modelo(p, n).isEmpty() && peso.get().isEmpty()) return Optional.empty();
        return Optional.of(List.of(peso.get(), unidades, volumen));
    }

    private static Optional<String> peso(NombreNormalizado n) {
        List<Double> pesos = n.medida("peso");
        if (pesos.isEmpty()) return Optional.of("");
        double mayor = pesos.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        boolean coinciden = pesos.stream().allMatch(g -> mayor - g <= TOLERANCIA * mayor);
        if (!coinciden) return Optional.empty();
        return Optional.of(Math.round(mayor / 10.0) * 10 + "g");
    }

    private static String unidades(Product p, NombreNormalizado n) {
        if (!n.medida("uds").isEmpty()) return Math.round(n.medida("uds").get(0)) + "u";
        Matcher m = PACK.matcher(n.texto());
        if (m.find()) return (m.group(1) != null ? m.group(1) : m.group(2)) + "u";
        return p.cantidadUnidades() > 1 ? p.cantidadUnidades() + "u" : "";
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || UNO.matcher(palabra).matches();
    }
}

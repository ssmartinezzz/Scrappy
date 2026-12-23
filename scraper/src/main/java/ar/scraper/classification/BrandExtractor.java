package ar.scraper.classification;


import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;

public class BrandExtractor {

    private static final String RUBRO_JUGUETES = "juguetes";

    private static final List<String> MARCAS_GENERALES = List.of(
        "Nike","Adidas","Puma","Reebok","New Balance","Asics","Saucony","Brooks",
        "Hoka","On Running","Salomon","Mizuno","Under Armour","Fila","Umbro",
        "Vans","Converse","DC","Etnies","Volcom","Quiksilver","Billabong",
        "The North Face","Columbia","Patagonia","Timberland","Merrell",
        "Topper","Flecha","Jaguar","Gola","Penalty","Olympikus",
        "Lacoste","Tommy","Calvin Klein","Levi's","Levis","Wrangler",
        "Champion","Kappa","Ellesse","Le Coq Sportif","Fred Perry",
        "Caterpillar","Keen","Palladium","Crocs","Birkenstock",
        "Bulks","Fuark","Harvey Willys","Harvey",
        "Gold Nutrition","Star Nutrition","Xtrenght","ENA","BSA",
        "Labs Nutrition","Body Advance","Grosz Nutrition","Optimum Nutrition",
        "Universal Nutrition","ETH Nutrition","BSN","Nutrex","Leguilab",
        "Innovanaturals","Mervick","Granger","Crudda","Gentech","PGN","Orihens",
        "Natulabs","AMPK","Pont","Natuliv","Entrenuts","Cellucor","Diabla","Muecas",
        "Integralmedica"
    );

    public static final List<String> MARCAS_DE_JUGUETES = List.of(
        "Funko","LEGO","Hot Wheels","Barbie","Ditoys","Dolce Bambino","Ruibal","Squishmallows",
        "Sanei","Pinypon","Hasbro","Banpresto","Zuru","LOL Surprise","Duravit","Rasti","Nerf",
        "Play Doh","Bandai","Cry Babies","Fisher Price","Good Smile","Tiny Love","Top Toys",
        "Matchbox","Mattel"
    );

    public static final List<String> MARCAS = Stream.concat(MARCAS_GENERALES.stream(), MARCAS_DE_JUGUETES.stream())
            .toList();

    private static final List<Pattern> MARCA_PATTERNS = MARCAS.stream()
            .map(m -> Pattern.compile("\\b" + Pattern.quote(m.toLowerCase()) + "\\b"))
            .collect(Collectors.toList());

    public String extraer(String nombre, String sitio) {
        return extraer(nombre, sitio, null, null);
    }

    public String extraer(String nombre, String sitio, String categoria, String rubro) {
        if (StringUtils.isBlank(nombre)) return "";
        String lower = nombre.toLowerCase();
        int limite = esDeJuguetes(categoria, rubro) ? MARCAS.size() : MARCAS_GENERALES.size();

        for (int i = 0; i < limite; i++) {
            if (MARCA_PATTERNS.get(i).matcher(lower).find()) return MARCAS.get(i);
        }

        return "";
    }

    private static boolean esDeJuguetes(String categoria, String rubro) {
        return RUBRO_JUGUETES.equals(rubro) || CategoryGroups.esCategoriaJuguetes(categoria);
    }
}

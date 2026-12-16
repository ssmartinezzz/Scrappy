package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.FamiliasDePrenda;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class PrendaLider {

    private static final String CLAVE = "Prenda";
    private static final Pattern SEPARADOR_DE_HOJA = Pattern.compile("[>/]");
    private static final Set<String> FILTRADAS_POR_PALABRA_SUELTA = Set.of("Peluche", "Alimentos");
    private static final Set<String> RUBROS_DE_PRENDA = Set.of("indumentaria", "deporte");
    private static final String BOTINES = "Botines";
    private static final String ZAPATILLA = "Zapatilla";
    private static final String[] MODELOS_DE_BOTIN = { " tiempo ", " gato ", " streetgato ", " reactgato " };
    private static final CalzadoPorModeloClassifier POR_MODELO = new CalzadoPorModeloClassifier();
    private static final String CORBATA = "corbata";
    private static final Pattern MONIO_LIDER = Pattern.compile("^\\s*mo(?:ñ|n\\u0303)os?(?!\\p{L})", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final String[] MONIO_VETO = { " pelo ", " cabello ", " regalo ", " vincha " };
    private static final Pattern GUIONES = Pattern.compile("[-&]+");
    private static final Set<String> TRAMOS_GENERICOS = Set.of(
        "hombre", "hombres", "mujer", "mujeres", "nino", "ninos", "nina", "ninas", "infantil", "kids", "unisex", "adulto");

    private static final String GRUPOS =
        "zapatilla|Zapatilla|Zapatilla Urbana,Zapatilla Running,Zapatilla Skate,Zapatilla Entrenamiento,Zapatilla Trekking,Sneaker,Pantufla;"
            + "calzado|Zapatilla|Zapatilla Urbana,Zapatilla Running,Zapatilla Skate,Zapatilla Entrenamiento,Zapatilla Trekking,Sneaker,"
            + "Botines,Botas,Borcego,Zapato,Mocasin,Ojotas,Pantufla,Sandalia;"
            + "botin|Botines|;"
            + "ojota|Ojotas|Sandalia;"
            + "zapato|Zapato|Mocasin;"
            + "mocasin|Mocasin|Zapato;"
            + "bota|Botas|Borcego;"
            + "borcego|Borcego|Botas;"
            + "pantufla|Pantufla|;"
            + "remera|Remera|Casaca,Musculosa,Top,Top Deportivo,Chomba;"
            + "camiseta|Remera|Casaca,Musculosa,Top,Top Deportivo,Chomba;"
            + "musculosa|Musculosa|Remera,Top,Top Deportivo;"
            + "buzo|Buzo|Campera,Sweater;"
            + "campera|Campera|Puffer,Piloto,Chaleco,Saco,Camisaco,Buzo;"
            + "chaleco|Chaleco|Puffer;"
            + "chomba|Chomba|;"
            + "sweater|Sweater|;"
            + "camisa|Camisa|Camisaco;"
            + "saco|Saco|;"
            + "top|Top|Top Deportivo,Corpino,Musculosa;"
            + "vestido|Vestido|Enterito;"
            + "faldavestido|Vestido|Pollera,Enterito;"
            + "pantalon|Pantalón|Jogging,Baggy,Jean,Calza,Short,Bermuda;"
            + "malla|Malla|;"
            + "short|Short|Malla,Bermuda;"
            + "bermuda|Bermuda|Short,Malla;"
            + "pollera|Pollera|;"
            + "calza|Calza|;"
            + "jean|Jean|Baggy;"
            + "jogging|Jogging|Pantalón,Baggy;"
            + "enterito|Enterito|;"
            + "medias|Medias|;"
            + "gorra|Gorra|Gorro;"
            + "gorro|Gorro|Gorra;"
            + "vincha|Vincha|;"
            + "guantes|Guantes|;"
            + "mochila|Mochila|Bolso,Riñonera;"
            + "bolso|Bolso|Mochila;"
            + "rinonera|Riñonera|Bolso;"
            + "cinturon|Cinturón|;"
            + "billetera|Billetera|;"
            + "bufanda|Bufanda|;"
            + "corbata|Corbata|;"
            + "body|Body|;"
            + "lentes|Lentes|;"
            + "bicicleta|Bicicleta|;"
            + "equipamiento|Equipamiento Deportivo|;"
            + "accesorio|Accesorio Deportivo|";

    private static final String NOMBRES =
        "zapatilla|zapatilla,zapatillas;"
            + "calzado|calzado,calzados;"
            + "botin|botin,botines;"
            + "ojota|ojota,ojotas,chinela,chinelas,sandalia,sandalias,zueco,zuecos,chancleta,chancletas;"
            + "zapato|zapato,zapatos,guillermina,guillerminas,nautico,nauticos,balerina,balerinas,ballerina,ballerinas,chatita,chatitas;"
            + "mocasin|mocasin,mocasines;"
            + "bota|bota,botas;"
            + "borcego|borcego,borcegos;"
            + "pantufla|pantufla,pantuflas;"
            + "remera|remera,remeras,remeron,remerones;"
            + "camiseta|camiseta,camisetas;"
            + "musculosa|musculosa,musculosas;"
            + "buzo|buzo,buzos,hoodie,hoodies,sudadera,sudaderas;"
            + "campera|campera,camperas;"
            + "chaleco|chaleco,chalecos;"
            + "chomba|chomba,chombas;"
            + "sweater|sweater,sweaters,cardigan,pulover;"
            + "camisa|camisa,camisas,blusa,blusas;"
            + "saco|saco,sacos,blazer;"
            + "top|top,tops,crop,crops|top cuello;"
            + "vestido|vestido,vestidos;"
            + "pantalon|pantalon,pantalones;"
            + "malla|malla,mallas,bikini,bikinis,traje de bano,trajes de bano,short de bano,shorts de bano;"
            + "short|short,shorts;"
            + "bermuda|bermuda,bermudas;"
            + "pollera|pollera,polleras,falda,faldas;"
            + "calza|calza,calzas,legging,leggings;"
            + "jean|jean,jeans;"
            + "jogging|jogging,joggings,jogger,joggers,jog;"
            + "enterito|enterito,enteritos;"
            + "medias|media,medias,calcetin,calcetines,soquete,soquetes;"
            + "gorra|gorra,gorras,cap,visera,viseras;"
            + "gorro|gorro,gorros,piluso,pilusos,beanie;"
            + "vincha|vincha,vinchas;"
            + "guantes|guante,guantes;"
            + "mochila|mochila,mochilas;"
            + "bolso|bolso,bolsos,cartera,carteras,bandolera,botinero,botineros,morral,morrales,"
            + "necessaire,neceser,tote bag,totebag,paletero,paleteros,raquetero,raqueteros;"
            + "rinonera|rinonera,rinoneras;"
            + "cinturon|cinturon,cinturones;"
            + "billetera|billetera,billeteras;"
            + "bufanda|bufanda,bufandas,cuello termico,cuellito termico,cuellito,cuello;"
            + "corbata|corbata,corbatas,corbatin,corbatines;"
            + "body|body,bodys,bodies,bodysuit,bodysuits,leotardo,leotardos|splash,mist,lotion,spray,cream,crema,butter,milk,oil,scrub,wash,"
            + "gel,shampoo,perfume,fragancia,advance,groomer,board,pump,band,cam,piercing;"
            + "lentes|lentes,lente de sol,lentes de sol,anteojos,antiparra,antiparras,gafa,gafas;"
            + "bicicleta|topmega;"
            + "equipamiento|raqueta,raquetas,palo,palos,bocha,bochas,grip,grips,overgrip,overgrips,cubregrip,cubregrips,"
            + "inflador,infladores,silbato,silbatos,antivibrador,antivibradores,pizarra tactica,patas de rana,snorkel,snorkels,funda hockey,funda para palo,funda porta palos,porta palos;"
            + "accesorio|venda,vendas,pantorrillera,pantorrilleras,gemelera,gemeleras,cabezal,cabezales,protector bucal,"
            + "protectores bucales,protector tibial,protectores tibiales,tapones de oido,tapones de oidos,tapones para oido,"
            + "tapon de oido,tapon para oido,clip nasal,pinza nasal,pinzas nasales,mangas,tobillera,tobilleras,muslera,musleras,"
            + "cinta kinesiologica";

    private static final String HOJAS =
        "calzado|calzado,calzados,running,training;"
            + "zapatilla|zapatillas,zapatilla;"
            + "botin|botines;"
            + "ojota|ojotas,chinelas,sandalias,zuecos;"
            + "pantufla|pantuflas;"
            + "remera|remeras,remera;"
            + "camiseta|camisetas;"
            + "musculosa|musculosas;"
            + "buzo|buzos;"
            + "campera|camperas,campera,abrigos;"
            + "chaleco|chalecos;"
            + "chomba|chombas;"
            + "sweater|sweaters;"
            + "camisa|camisas;"
            + "saco|sacos;"
            + "top|tops,top;"
            + "calza|calzas,calza;"
            + "pantalon|pantalones,pantalon,pantalones calzas;"
            + "malla|trajes de bano,traje de bano,short de bano,shorts de bano,trajesdebano;"
            + "bermuda|bermudas,shorts bermudas;"
            + "short|shorts,short;"
            + "faldavestido|polleras vestidos;"
            + "pollera|polleras,pollera;"
            + "jean|jeans;"
            + "jogging|joggers;"
            + "enterito|monos;"
            + "medias|medias,packdemedias;"
            + "gorra|gorras;"
            + "gorro|gorros;"
            + "vincha|vinchas;"
            + "guantes|guantes;"
            + "mochila|mochilas;"
            + "bolso|bolsos,carteras,botineros,paleteros;"
            + "rinonera|rinoneras;"
            + "corbata|corbatas;"
            + "body|bodys,bodies;"
            + "lentes|antiparras,gafas;"
            + "bufanda|cuellos termicos,cuello,cuellos;"
            + "equipamiento|palos de hockey,palos hockey,paloshockey,palosdehockey,raquetas,grips,cubregrips,bochas,bocha,"
            + "infladores,silbatos,antivibradores,redes;"
            + "accesorio|vendas,vendas elasticas,vendaselasticas,mangas,musleras,tobilleras,protectores bucales,"
            + "protectoresbucales,tapones,oidos,pantorrilleras";

    private record Grupo(String porDefecto, Set<String> compatibles) {}

    private static final Map<String, Grupo> POR_GRUPO = grupos();
    private static final LeadingNounRules POR_NOMBRE = reglas(NOMBRES);
    private static final LeadingNounRules POR_HOJA = reglas(HOJAS);

    private PrendaLider() {
    }

    static boolean aplicaA(String rubro) {
        return StringUtils.isBlank(rubro) || RUBROS_DE_PRENDA.contains(rubro);
    }

    static String reconciliar(String categoria, String nombre, String hoja) {
        String texto = StringUtils.defaultString(nombre);
        String delNombre = esMonio(texto) ? CORBATA : POR_NOMBRE.resolver(CLAVE, texto);
        String grupo = delNombre.isEmpty() ? grupoDeLaHoja(hoja) : delNombre;
        return grupo.isEmpty() ? categoria : decidir(categoria, POR_GRUPO.get(grupo), texto);
    }

    private static boolean esMonio(String nombre) {
        return MONIO_LIDER.matcher(nombre).find() && !TextoClasificable.de(nombre).contiene(MONIO_VETO);
    }

    private static String decidir(String categoria, Grupo grupo, String nombre) {
        String decidida = conciliar(categoria, grupo, nombre);
        return esBotinPorModelo(decidida, grupo, nombre) ? BOTINES : decidida;
    }

    private static String conciliar(String categoria, Grupo grupo, String nombre) {
        if (grupo.compatibles().contains(categoria)) return categoria;
        if (!categoria.isEmpty() && !esAjusteable(categoria)) return categoria;
        return refinar(grupo, nombre);
    }

    private static boolean esBotinPorModelo(String categoria, Grupo grupo, String nombre) {
        return ZAPATILLA.equals(categoria) && grupo.compatibles().contains(BOTINES)
            && TextoClasificable.de(nombre).contiene(MODELOS_DE_BOTIN);
    }

    private static boolean esAjusteable(String categoria) {
        return FamiliasDePrenda.esPrenda(categoria) || FILTRADAS_POR_PALABRA_SUELTA.contains(categoria);
    }

    private static String refinar(Grupo grupo, String nombre) {
        if (!ZAPATILLA.equals(grupo.porDefecto())) return grupo.porDefecto();
        String porModelo = POR_MODELO.clasificar(TextoClasificable.de(nombre));
        return grupo.compatibles().contains(porModelo) ? porModelo : grupo.porDefecto();
    }

    private static String grupoDeLaHoja(String hoja) {
        if (StringUtils.isBlank(hoja)) return "";
        String[] tramos = SEPARADOR_DE_HOJA.split(hoja);
        for (int i = tramos.length - 1; i >= 0; i--) {
            String tramo = GUIONES.matcher(tramos[i].trim()).replaceAll(" ");
            if (StringUtils.isBlank(tramo) || TRAMOS_GENERICOS.contains(AccentStripper.strip(tramo.toLowerCase()))) continue;
            return POR_HOJA.resolver(CLAVE, tramo);
        }
        return "";
    }

    private static Map<String, Grupo> grupos() {
        Map<String, Grupo> grupos = new HashMap<>();
        for (String fila : GRUPOS.split(";")) {
            String[] partes = fila.split("\\|", -1);
            Set<String> compatibles = Arrays.stream(partes[2].split(",")).filter(StringUtils::isNotEmpty)
                .collect(Collectors.toCollection(java.util.HashSet::new));
            compatibles.add(partes[1]);
            grupos.put(partes[0], new Grupo(partes[1], Set.copyOf(compatibles)));
        }
        return Map.copyOf(grupos);
    }

    private static String palabras(String lista) {
        return Arrays.stream(lista.split(",")).map(palabra -> " " + palabra + " ").collect(Collectors.joining(","));
    }

    private static LeadingNounRules reglas(String tabla) {
        String vocabulario = Arrays.stream(tabla.split(";"))
            .map(fila -> fila.split("\\|"))
            .map(partes -> "pr|" + partes[0] + "|" + palabras(partes[1]) + "||" + (partes.length > 2 ? palabras(partes[2]) : ""))
            .collect(Collectors.joining(";"));
        return new LeadingNounRules(vocabulario, Map.of(CLAVE, "pr"), "");
    }
}

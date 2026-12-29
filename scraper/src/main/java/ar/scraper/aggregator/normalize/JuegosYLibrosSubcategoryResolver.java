package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class JuegosYLibrosSubcategoryResolver {

    static final String ROMPECABEZAS = "Rompecabezas";
    private static final String ALIMENTOS = "Alimentos";
    private static final String CLASICOS = "Clásicos";
    private static final String ESTRATEGIA = "Estrategia";
    private static final String CARTAS = "Cartas";
    private static final String MANGA = "Manga";
    private static final String ARTE_Y_GUIAS = "Arte y Guías";

    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9+]+");
    private static final Pattern MILES = Pattern.compile("(?<=\\d)\\.(?=\\d{3}\\b)");
    private static final Pattern PIEZAS = Pattern.compile("\\bx?([0-9]+) ?(?:piezas?|pzas?|pcs|pieces?)\\b");
    private static final Pattern EN_VOLUMEN = Pattern.compile("\\b[34]d\\b(?!.*\\blenticular\\b)");

    private record Regla(String sub, Pattern patron, Pattern veto) {
    }

    private static final List<Regla> JUEGOS = List.of(
            regla("Expansiones", "\\b(?:expansion(?:es)?|starter pack|booster coleccionable|folios)\\b"),
            regla("Adultos", "\\b(?:adultos?|\\+18|mierda|previas?|jodita|chupala|sin censura|fucking|hdp|too match|mesa para dos|couples|parejas|verdad o (?:reto|consecuencia)|mal trago|bar bestial|atr|ah re|quien de ustedes|celulares en juego|meme|influencer|hashtag)\\b",
                    "\\b(?:lucky numbers|derby|magnate|sorry)\\b"),
            regla(CARTAS, "\\b(?:monopoly\\b.*\\bdeal|juego de cartas monopoly)\\b"),
            regla(ESTRATEGIA, "\\bmonopoly\\b"),
            regla("Naipes y Póker", "\\b(?:poker|naipes?|cartas espanolas|baraja|playing cards|hanafuda|casino|ruleta|dados)\\b", "\\b(?:generala|lanza agua)\\b"),
            regla("Mesa de Juego", "\\b(?:metegol|pool|ping pong|tejo|bolos|bowling|flipper|pinball|curling|mini golf|mini futbol|basket|basquet|super football|futbol de mesa|hockey de mesa)\\b"),
            regla(CLASICOS, "\\b(?:ajedrez|damas|checkers|backgamm?on|ludo|ludomatic|lotermatic|oca|domino|bingo|loteria|burak(?:o|ito)|rummy|ta te ti|tateti|tic tac toe|generala|yahtzee|batalla naval|battleship|combate en el mar|senku|mancala"
                    + "|solitario|cubilete|conecta 4|cuatro en linea|4 en linea|match four|connecto|ponte en linea|ahorcado|palitos|toboganes|escaleras|sorry|juego del 15|quoridor|tutti frutti|sequence|cobras de shanghai|quindiche)\\b"),
            regla("Infantil y Memoria", "\\b(?:memo\\w*|memoria|simon|zkor|loto|infantil(?:es)?|didactic[oa]s?|educativ[oa]s?|mis primer[oa]s|primeros numeros|primeras palabras|aprend\\w+|opuestos|encastres?|para ninos|paw patrol|bluey|monstruo de colores"
                    + "|pepin|zanahorias|granja|las familias|donde viven|que animal es|zoologico|conejos en el huerto|rastrillo|chanchitos|play doh|mi campo|bichitos|busqueda del tesoro|doggy teacher|emociones|cuentos|dividir|sumas y restas)\\b"),
            regla("Dibujo y Palabras", "\\b(?:pictionary|dibu(?:jo|jar)?|digalo|scrabble|palabras?|letras?|tabu|taboo|mimica|boggle|crucigramas?|rapigrama|oraciones|word bank|scrawl|sketch|ilustrazos|espiro|mandalas|que artista|unanimo|codenames|codigo secreto)\\b"),
            regla("Preguntas y Trivia", "\\b(?:preguntados|trivia|carrera de mente|preguntas?|argentino sos|(?:mr|mister) sabio|erudito|melomano|cuestiones|adivin\\w+|quien (?:sera|soy|es|esta|puede ser)|que soy|ke ?soy|dime que|que paso primero|color brain|super mente|acertijos"
                    + "|verdadero o falso|say my name|la historia de|que ves|wavelength|longitud de onda|imagine|imagina|cine pochoclero|cine pochocloso|segundos)\\b"),
            regla("Destreza", "\\b(?:jenga|twister|torre|tower|equilibrio|balancing|balance|kluster|rompe ?hielo|ice breaker|cracking ice|sobre hielo|salta\\w*|jump\\w*|fuera pirata|fantasma blitz|destreza|agilidad|rapidez|velocidad|veloz|contra reloj|emboque|punteria"
                    + "|dobble|attack|operacion|operation|operando|opera al|que me pasa doctor|lanza agua|lanzamiento|pistola|espadas|martillo|atrapa|knock|pesca\\w*|fishing|gallito ciego|aplast\\w+|bolitas|balls?|blow up|break out|no dejes caer|ladrillos"
                    + "|speed stacks|tumblers|cuckoo|frogy|popo|huevazos|apilando|gravedad cero|iceberg|desafio (?:magnetico|espacial|del limon)|crazy gorilla|monky|erizo|pinguinos?|papitas|donuts|girasol|spunky|touch game|color (?:race|dance|spring)"
                    + "|arbol loco|arena movediza|pulgas|gusanos|seal fun|dog rush|tacho|no la aplastes|fallen down|limon|burrito|vista rapida|pasa manos|crazy boat|gloton[ae]s)\\b"),
            regla("Ingenio", "\\b(?:ingenio|laberinto|cubo (?:magico|7)|cubo rubik|rubik s?|rubiks|nexcube|hanayama|logica|magia|mago|trucos|topgram|tangram|katamino|ubongo|tantrix|clave secreta|caja fuerte|dr eureka|quarto|punto unico|mecanico|trabado|switcher|brick like this)\\b"),
            regla(ESTRATEGIA, "\\b(?:magnate|trust|carcass?onn?e|catan|aventureros al tren|teg|risk|akropolis|estrateg\\w+|dixit|heat|magic maze|senor de los anillos|estanciero|clue|detectives?|agente secreto|azul|7 wonders|splendor|negocios?|millonaria"
                    + "|juego de (?:la vida|life)|la vida|carrera de vivir|bucanero|exit|isla (?:prohibida|del tesoro)|hellapagos|olympikos|guerra|board game|cities|gangsters|gansters|viaje al centro|cruce de los andes|crisis|jumanji|retro park|pistas cruzadas"
                    + "|la grieta|codigo cinco|bang|atenea|pic a capi|juego de rol|banco|la isla)\\b"),
            regla(CARTAS, "\\b(?:cartas?|card game|uno|maldon|skip bo|fase 10|hanabi|chancho va|casita robada|taco gato|taco cumple|coyote|virus|exploding kittens)\\b"));

    private static final List<Regla> LIBROS = List.of(
            regla("Cómic", "\\b(?:comics?|historieta|novela grafica)\\b"),
            regla(ARTE_Y_GUIAS, "\\b(?:artbook|art book|the art of (?:splatoon|super mario)|art artifacts|hyrule historia|encyclopedia|enciclopedia|complete official guide|companion guide|official guide|guia de personajes|passport to|journal|instruction book|illustrations)\\b"),
            regla("Infantil y Actividades", "\\b(?:actividades|activity book|stickers?|didactico|infantil|cuentos?|storybook|golden book|abremente|doble cara|mi primer libro|para colorear|pinta|dinosaurios?|futbol mundial extremo|campeones del mundo)\\b"),
            regla(MANGA, "\\b(?:mangas?|ivrea|kanzenban|databook|tomo|ovni|kemuri|dandadan|one piece|blue lock|captain tsubasa|cardcaptor sakura|frieren|fullmetal alchemist|demon slayer|yu yu hakusho|inio asano|junji ito|the legend of zelda 0[0-9]|death note)\\b"
                    + "|^[a-z0-9 ]+ [0-9]{2,3}$", "^(?:libro|book|almanaque|agenda|cuaderno)\\b"),
            regla("Novela", "\\b(?:novela|los padecientes|la voz ausente|espiritu animal)\\b"),
            regla("Filosofía", "\\b(?:seneca|epictetus|epicteto|marco aurelio|meditaciones|filosofia|sun tzu|samurai|kybalion|nietzsche|platon|aristoteles|kahlil gibran)\\b"),
            regla("Salud", "\\b(?:sibo|fibromialgia|biopausia|agotados|ganas de comer|reseteo|facundo pereyra|nutricion|upgrade cerebral|saber acompanar)\\b"),
            regla("Negocios y Finanzas", "\\b(?:dinero|money|rico|rica|rich|riches|riquezas?|millonari[oa]s?|finanzas|inversora?|ventas|vender|closer|ofertas de|ceo|lideres|negocios?|adam smith|babylon|babilonia|public speaking|pobreza|poverty|diamantes)\\b"),
            regla("Autoayuda", "\\b(?:napoleon hill|habitos|autoayuda|ansiedad|mente|mental|mind|exito|success|amor|emocional|psicologia|terapia|coraje|disciplina|ego|sutil arte|zonas erroneas|ryan holiday|rojas estape|dispenza|brian weiss|robin sharma|robert greene"
                    + "|gabriel rolon|bachrach|james allen|atkinson|haanel|holmes|bristol|kohe|collier|orison|conwell|stone|kurt|lucia|lopata|gomez badia|schwindt|cerutti|arraez|tajes|leri|estrada|broli|hartman|benedetti|morinigo|mendlowicz|frankl|sigman|maruso|tarot|poder)\\b"));

    private static final Map<String, List<Regla>> POR_CATEGORIA = Map.of(
            "Juego de Mesa", JUEGOS,
            "Libro", LIBROS,
            ALIMENTOS, List.of(regla("Golosinas", "\\b(?:candy|candies|mints|sours|pez|gomitas|jellies|caramelos|golosinas?|chupetin(?:es)?)\\b", "\\b(?:proteic[oa]s?|creatina|vitaminas?)\\b")));

    private JuegosYLibrosSubcategoryResolver() {
    }

    static boolean handles(String categoria) {
        return ROMPECABEZAS.equals(categoria) || POR_CATEGORIA.containsKey(categoria);
    }

    static String sub(String categoria, String nombre) {
        String texto = NO_ALNUM.matcher(MILES.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll("")).replaceAll(" ").trim();
        if (ROMPECABEZAS.equals(categoria)) return porPiezas(texto);
        return POR_CATEGORIA.get(categoria).stream()
                .filter(r -> r.patron().matcher(texto).find() && !r.veto().matcher(texto).find())
                .map(Regla::sub).findFirst().orElse("");
    }

    private static String porPiezas(String texto) {
        if (EN_VOLUMEN.matcher(texto).find()) return "Rompecabezas 3D";
        Matcher piezas = PIEZAS.matcher(texto);
        long cantidad = piezas.results().mapToLong(m -> Long.parseLong(m.group(1))).max().orElse(0);
        if (cantidad == 0) return "";
        if (cantidad <= 100) return "Hasta 100 Piezas";
        if (cantidad <= 500) return "101 a 500 Piezas";
        if (cantidad <= 1000) return "501 a 1000 Piezas";
        return cantidad <= 2000 ? "1001 a 2000 Piezas" : "Más de 2000 Piezas";
    }

    private static Regla regla(String sub, String patron) {
        return regla(sub, patron, "(?!)");
    }

    private static Regla regla(String sub, String patron, String veto) {
        return new Regla(sub, Pattern.compile(patron), Pattern.compile(veto));
    }
}

package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoriasPartidas;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class CorteDeProducto {

    private static final String PEQUENO = "Pequeño Electrodoméstico";
    private static final String COCINA_Y_HORNO = "Cocina y Horno";
    private static final String LAVARROPAS = "Lavarropas";
    private static final String HELADERA = "Heladera";
    private static final String CAMPANA_Y_EXTRACTOR = "Campana y Extractor";
    private static final String CALEFACTOR = "Calefactor";
    private static final String ASPIRADORA = "Aspiradora";
    private static final String CABELLO = "Cuidado del Cabello";
    private static final String REPUESTO = CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO;
    private static final String PERSONAL = CategoriasPartidas.CUIDADO_PERSONAL;
    private static final String COSTURA = CategoriasPartidas.PLANCHA_Y_COSTURA;
    private static final String BAZAR = "Bazar";
    private static final String CUALQUIERA = null;
    private static final String SIN_SUB = "";

    private static final String ILUMINACION = "Iluminación";
    private static final String ACCESORIO_DE_AUTO = "Accesorio de Auto";
    private static final String NEUMATICO_Y_RUEDA = "Neumático y Rueda";
    private static final String LAMPARA = CategoriasPartidas.LAMPARA_Y_APLIQUE;
    private static final String EXTERIOR = CategoriasPartidas.ILUMINACION_DE_EXTERIOR;
    private static final String TIRA = CategoriasPartidas.TIRA_LED_Y_ACCESORIO;

    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern PREFIJO_DE_VENTA = Pattern.compile(
            "^(?:(?:combo|set|kit|pack|juego|reacondicionad[oa]|outlet|x[0-9]*|[0-9]+) )+");

    private record Regla(String origen, String subOrigen, Pattern patron, String destino, String sub) {
    }

    private static final List<Regla> REGLAS = List.of(
            regla(ILUMINACION, "^floron decorativo\\b", LAMPARA, ""),
            regla(ILUMINACION, "^lampara led high power\\b", CategoriasPartidas.LAMPARITA, ""),
            regla(ILUMINACION, "Reflector", CUALQUIERA, CategoriasPartidas.REFLECTOR, ""),
            regla(ILUMINACION, "Tira LED", CUALQUIERA, TIRA, "Tira"),
            regla(ILUMINACION, "Portalámpara", CUALQUIERA, TIRA, "Portalámpara"),
            regla(ILUMINACION, "^(?:fuente|driver|transformador|controlador[a]?)\\b", TIRA, "Fuente y Driver"),
            regla(ILUMINACION, "^(?:macroled skyline (?:[a-z]+ )?)?(?:riel|acople|acoplador|conector)\\b", TIRA, "Riel"),
            regla(ILUMINACION, "Guirnalda", CUALQUIERA, EXTERIOR, "Guirnalda"),
            regla(ILUMINACION, "\\btortugas?\\b", EXTERIOR, "Tortuga"),
            regla(ILUMINACION, "^(?!.*sistema solar).*\\bsolar\\b", EXTERIOR, "Solar"),
            regla(ILUMINACION, "\\b(?:estacas?|balizas?)\\b", EXTERIOR, "Estaca"),
            regla(ILUMINACION, "Farol y Estaca", CUALQUIERA, EXTERIOR, "Farol"),
            regla(ILUMINACION, "^luminaria (?:publica|via|vial|farola)\\b", EXTERIOR, "Farol"),
            regla(ILUMINACION, "Lamparita", CUALQUIERA, CategoriasPartidas.LAMPARITA, ""),
            regla(ILUMINACION, "Colgante", CUALQUIERA, LAMPARA, "Colgante"),
            regla(ILUMINACION, "Plafón", CUALQUIERA, LAMPARA, "Plafón"),
            regla(ILUMINACION, "Aplique", CUALQUIERA, LAMPARA, "Aplique"),
            regla(ILUMINACION, "Velador", CUALQUIERA, LAMPARA, "Velador"),
            regla(ILUMINACION, "Lámpara de Pie", CUALQUIERA, LAMPARA, "Lámpara de Pie"),
            regla(ILUMINACION, "Spot", CUALQUIERA, LAMPARA, "Spot"),
            regla(ILUMINACION, "Panel y Listón", CUALQUIERA, LAMPARA, "Panel y Listón"),
            regla(ILUMINACION, "^(?:difusor|artefacto|arana|aro de embutir|paneles?)\\b|\\b(?:lampara|lamp|aplique|plafon)\\b(?!.*emergencia)", LAMPARA, ""),
            regla(ACCESORIO_DE_AUTO, NEUMATICO_Y_RUEDA, "^camaras?\\b", CategoriasPartidas.NEUMATICO, "Cámara"),
            regla(ACCESORIO_DE_AUTO, NEUMATICO_Y_RUEDA, "^(?:llantas?|ruedas?)\\b", CategoriasPartidas.NEUMATICO, "Llanta y Rueda"),
            regla(ACCESORIO_DE_AUTO, NEUMATICO_Y_RUEDA, "^(?:neumaticos?|cubiertas?)\\b|^(?!tuerca).*\\bz?r ?(?:1[2-9]|2[0-4])c?\\b",
                    CategoriasPartidas.NEUMATICO, "Cubierta"),
            regla(PERSONAL, "\\b(?:depiladora|depilacion)\\b", PERSONAL, "Depiladora"),
            regla(PERSONAL, "\\b(?:afeitadora|afeitar|afeitado|recortadora?|multigroom|maquinilla|oneblade|trimmer|shaver|cortapelos?|cortabarba|cortacabello|cortadora|clipper)\\b",
                    PERSONAL, "Afeitadora y Cortadora"),
            regla(PEQUENO, "^(?!.*(?:electric|[0-9] ?w\\b|watt)).*\\b(?:prensa (?:manual )?francesa|moka|italiana|cafetera manual|bialetti)\\b", BAZAR, SIN_SUB),
            regla(PEQUENO, "^(?:molinillo|tiernizador|rallador|exprimidor|picador[a]?|cortadora de fiambres?|maquina (?:de|para) pastas?)\\b.*\\bmanual\\b",
                    BAZAR, SIN_SUB),
            regla(PEQUENO, "^tetera\\b(?!.*electric)", BAZAR, SIN_SUB),
            regla(PEQUENO, "^(?!.*(?:mascota|perro|pet )).*\\bgrooming\\b", PERSONAL, "Afeitadora y Cortadora"),
            regla(PEQUENO, "\\bmaquina (?:de |para )?coser\\b", COSTURA, "Máquina de Coser"),
            regla(PEQUENO, "\\bvaporizador (?:de )?(?:prendas|ropa)\\b", COSTURA, "Plancha de Ropa"),
            regla(PEQUENO, "Plancha de Ropa", CUALQUIERA, COSTURA, "Plancha de Ropa"),
            regla(PEQUENO, "^balanza\\b.*\\b(?:cocina|cafe|alimentos)\\b", CategoriasPartidas.BALANZA, "Cocina"),
            regla(PEQUENO, "^balanza\\b.*\\b(?:comercial|colgante|plataforma|industrial|precio|(?:[3-9]0|[1-9][0-9]{2}) ?k(?:g|ilos))\\b",
                    CategoriasPartidas.BALANZA, "Comercial"),
            regla(PEQUENO, "^balanza\\b", CategoriasPartidas.BALANZA, "Personal"),
            regla(PEQUENO, "^(?:espumador|espumero|batidor de leche)\\b", CategoriasPartidas.CAFETERA, "Espumador"),
            regla(PEQUENO, "^molinillo\\b(?!.*\\b(?:pimienta|pimentero|salero|sal|especias)\\b)", CategoriasPartidas.CAFETERA, "Molinillo"),
            regla(PEQUENO, "Cafetera", "\\b(?:capsulas?|capsulera|nespresso|dolce gusto|nescafe|essenza|vertuo|inissia)\\b",
                    CategoriasPartidas.CAFETERA, "Cápsulas"),
            regla(PEQUENO, "Cafetera", "\\b(?:express?|espresso|expreso|super ?automatic[oa]|cappuccino|capuccino|bares|dedica|barista)\\b",
                    CategoriasPartidas.CAFETERA, "Express"),
            regla(PEQUENO, "Cafetera", "\\b(?:filtro|goteo|percoladora|americana|jarra|tazas|pocillos)\\b", CategoriasPartidas.CAFETERA, "Filtro"),
            regla(PEQUENO, "Cafetera", CUALQUIERA, CategoriasPartidas.CAFETERA, SIN_SUB),
            regla(PEQUENO, "^picador[a]?\\b", CategoriasPartidas.LICUADORA_Y_PROCESADORA, "Picadora"),
            regla(PEQUENO, "Licuadora y Exprimidor", "\\b(?:exprimidor[a]?|juguera|extractor de jugos?)\\b",
                    CategoriasPartidas.LICUADORA_Y_PROCESADORA, "Exprimidor y Juguera"),
            regla(PEQUENO, "Licuadora y Exprimidor", "\\blicuadora de mano\\b|\\bmixer\\b", CategoriasPartidas.BATIDORA_Y_MIXER, "Mixer"),
            regla(PEQUENO, "Licuadora y Exprimidor", CUALQUIERA, CategoriasPartidas.LICUADORA_Y_PROCESADORA, "Licuadora"),
            regla(PEQUENO, "Procesadora", CUALQUIERA, CategoriasPartidas.LICUADORA_Y_PROCESADORA, "Procesadora"),
            regla(PEQUENO, "Batidora y Mixer", "\\b(?:mixer|minipimer)\\b", CategoriasPartidas.BATIDORA_Y_MIXER, "Mixer"),
            regla(PEQUENO, "Batidora y Mixer", "\\b(?:pie|planetaria|bowl|amasadora|kitchenaid|artisan)\\b",
                    CategoriasPartidas.BATIDORA_Y_MIXER, "Batidora de Pie"),
            regla(PEQUENO, "Batidora y Mixer", CUALQUIERA, CategoriasPartidas.BATIDORA_Y_MIXER, "Batidora de Mano"),
            regla(PEQUENO, "Freidora", "^(?!.*(?:(?<!sin )\\baceite\\b|\\bindustrial\\b))", CategoriasPartidas.FREIDORA_DE_AIRE, SIN_SUB),
            regla(PEQUENO, "Freidora", CUALQUIERA, PEQUENO, SIN_SUB),
            regla(PEQUENO, "Pava Eléctrica", CUALQUIERA, CategoriasPartidas.PAVA_ELECTRICA, SIN_SUB),
            regla(PEQUENO, "Tostadora y Sandwichera", "\\b(?:waflera|waflero|waffles?)\\b", CategoriasPartidas.TOSTADORA_Y_SANDWICHERA, "Waflera"),
            regla(PEQUENO, "Tostadora y Sandwichera", "\\b(?:sandwichera|sanwichera|sandwichero|panini|paninera|grill|parrilla)\\b",
                    CategoriasPartidas.TOSTADORA_Y_SANDWICHERA, "Sandwichera"),
            regla(PEQUENO, "Tostadora y Sandwichera", CUALQUIERA, CategoriasPartidas.TOSTADORA_Y_SANDWICHERA, "Tostadora"),
            regla(PEQUENO, "^(?:recortador[a]?|bodygroom|cortapelos?)\\b", PERSONAL, "Afeitadora y Cortadora"),
            regla(PEQUENO, "^secadora de (?:cabello|pelo)\\b", PERSONAL, "Secador de Pelo"),
            regla(PEQUENO, "^plancha rizador[a]?\\b", PERSONAL, "Planchita y Rizador"),
            regla(PEQUENO, "^vaporizador plancha\\b", COSTURA, "Plancha de Ropa"),
            regla(PEQUENO, "^bolsas? (?:para )?aspirador", REPUESTO, SIN_SUB),
            regla(PEQUENO, "^(?:horno|hornito)\\b(?!.*\\bpan\\b)", CategoriasPartidas.HORNO, SIN_SUB),
            regla(PEQUENO, "Secador de Pelo", CUALQUIERA, PERSONAL, "Secador de Pelo"),
            regla(PEQUENO, "Planchita y Rizador", CUALQUIERA, PERSONAL, "Planchita y Rizador"),
            regla(PEQUENO, "Afeitadora y Cortadora", CUALQUIERA, PERSONAL, "Afeitadora y Cortadora"),
            regla(PEQUENO, "Depiladora", CUALQUIERA, PERSONAL, "Depiladora"),
            regla(CABELLO, "^(?:cepillo )?(?:secador|alisador)\\b|^cepillo secador\\b", PERSONAL, "Secador de Pelo"),
            regla(CABELLO, "^planchita\\b", PERSONAL, "Planchita y Rizador"),
            regla(COCINA_Y_HORNO, "Cocina", CUALQUIERA, CategoriasPartidas.COCINA, SIN_SUB),
            regla(COCINA_Y_HORNO, "Horno", CUALQUIERA, CategoriasPartidas.HORNO, SIN_SUB),
            regla(COCINA_Y_HORNO, "Anafe", CUALQUIERA, CategoriasPartidas.ANAFE, SIN_SUB),
            regla(COCINA_Y_HORNO, "Microondas", CUALQUIERA, CategoriasPartidas.MICROONDAS, SIN_SUB),
            regla(HELADERA, "\\bconservadora\\b|\\b(?:heladera|freezer)(?: freezer)? portatil\\b", "Conservadora", SIN_SUB),
            regla(HELADERA, "Freezer", CUALQUIERA, CategoriasPartidas.FREEZER, SIN_SUB),
            regla(HELADERA, "Cava", CUALQUIERA, CategoriasPartidas.CAVA_Y_EXHIBIDORA, "Cava"),
            regla(HELADERA, "Exhibidora", CUALQUIERA, CategoriasPartidas.CAVA_Y_EXHIBIDORA, "Exhibidora"),
            regla(LAVARROPAS, "Secarropas", CUALQUIERA, CategoriasPartidas.SECARROPAS, SIN_SUB),
            regla(LAVARROPAS, "Lavavajillas", CUALQUIERA, CategoriasPartidas.LAVAVAJILLAS, SIN_SUB),
            regla(LAVARROPAS, "\\blava ?seca(?:rropas?|s)?\\b", LAVARROPAS, "Lavasecarropas"),
            regla(CAMPANA_Y_EXTRACTOR, "\\b(?:unas|manicura|manicuria)\\b", PERSONAL, SIN_SUB),
            regla(CAMPANA_Y_EXTRACTOR, "\\bcampana\\b", CategoriasPartidas.CAMPANA, SIN_SUB),
            regla(CAMPANA_Y_EXTRACTOR, "^purificador\\b(?!.*\\b(?:aire|agua|rotoplas|sobremesada|ozono)\\b)",
                    CategoriasPartidas.PURIFICADOR_DE_COCINA, SIN_SUB),
            regla(CAMPANA_Y_EXTRACTOR, "^extractor\\b(?!.*\\bpulgadas\\b).*(?:\\bpurificador\\b|\\b60 ?cm\\b|\\bdoble filtro\\b)",
                    CategoriasPartidas.PURIFICADOR_DE_COCINA, SIN_SUB),
            regla(CAMPANA_Y_EXTRACTOR, "^extractor\\b(?!.*\\bclips\\b)", CategoriasPartidas.EXTRACTOR, SIN_SUB),
            regla(CALEFACTOR, "^(?:accesorios?|kit (?:de )?instalacion|instalacion|cano|tramo|sombrerete|conducto|ventilacion|salida)\\b",
                    REPUESTO, SIN_SUB),
            regla(CALEFACTOR, "^(?!.*\\bgas\\b).*(?:\\ba lena\\b|\\bsalamandra\\b|\\bbosca\\b)", CALEFACTOR, "Salamandra y Leña"),
            regla(CALEFACTOR, "\\bhogar\\b.*\\bgas\\b|\\bchimenea\\b.*\\bgas\\b", CALEFACTOR, "Hogar a Gas"),
            regla(CALEFACTOR, "\\btoallero\\b", CALEFACTOR, "Toallero"),
            regla(CALEFACTOR, "\\btiro natural\\b", CALEFACTOR, "Tiro Natural"),
            regla(CALEFACTOR, "\\b(?:vitroconvector|termoconvector)\\b", CALEFACTOR, "Convector"),
            regla(CALEFACTOR, "\\btiro balanceado\\b|\\b[0-9]{4} ?tb\\b|\\btb ?[0-9]{4}\\b", CALEFACTOR, "Tiro Balanceado"),
            regla(CALEFACTOR, SIN_SUB, "\\b(?:electrico|electrica|[0-9]+ ?w|watts|infra ?rojo|cuarzo|halogen[oa])\\b", CALEFACTOR, "Eléctrico"),
            regla(ASPIRADORA, "^(?:bolsas?|filtros?|boquillas?|cepillos?|repuestos?|accesorios?|manguera)\\b|^kit (?:de )?repuestos?\\b",
                    REPUESTO, SIN_SUB),
            regla(ASPIRADORA, "\\bmaquina (?:de |para )?coser\\b", COSTURA, "Máquina de Coser"),
            regla(ASPIRADORA, "^(?:plancha|centro de planchado)\\b", COSTURA, "Plancha de Ropa"),
            regla(ASPIRADORA, "\\b(?:robot|limpia ?fondos?|aspiradora)\\b.*\\b(?:piletas?|piscinas?)\\b", "Accesorio de Pileta", SIN_SUB));

    private static final Map<String, String> FAMILIAS = Map.ofEntries(
            Map.entry(CategoriasPartidas.LAMPARA_Y_APLIQUE, ILUMINACION),
            Map.entry(CategoriasPartidas.LAMPARITA, ILUMINACION),
            Map.entry(CategoriasPartidas.REFLECTOR, ILUMINACION),
            Map.entry(CategoriasPartidas.ILUMINACION_DE_EXTERIOR, ILUMINACION),
            Map.entry(CategoriasPartidas.TIRA_LED_Y_ACCESORIO, ILUMINACION),
            Map.entry(CategoriasPartidas.NEUMATICO, ACCESORIO_DE_AUTO),
            Map.entry(CategoriasPartidas.CAFETERA, PEQUENO),
            Map.entry(CategoriasPartidas.LICUADORA_Y_PROCESADORA, PEQUENO),
            Map.entry(CategoriasPartidas.BATIDORA_Y_MIXER, PEQUENO),
            Map.entry(CategoriasPartidas.FREIDORA_DE_AIRE, PEQUENO),
            Map.entry(CategoriasPartidas.PAVA_ELECTRICA, PEQUENO),
            Map.entry(CategoriasPartidas.TOSTADORA_Y_SANDWICHERA, PEQUENO),
            Map.entry(PERSONAL, PEQUENO),
            Map.entry(COSTURA, PEQUENO),
            Map.entry(CategoriasPartidas.BALANZA, PEQUENO),
            Map.entry(CategoriasPartidas.COCINA, COCINA_Y_HORNO),
            Map.entry(CategoriasPartidas.HORNO, COCINA_Y_HORNO),
            Map.entry(CategoriasPartidas.ANAFE, COCINA_Y_HORNO),
            Map.entry(CategoriasPartidas.MICROONDAS, COCINA_Y_HORNO),
            Map.entry(CategoriasPartidas.FREEZER, HELADERA),
            Map.entry(CategoriasPartidas.CAVA_Y_EXHIBIDORA, HELADERA),
            Map.entry(CategoriasPartidas.SECARROPAS, LAVARROPAS),
            Map.entry(CategoriasPartidas.LAVAVAJILLAS, LAVARROPAS),
            Map.entry(CategoriasPartidas.CAMPANA, CAMPANA_Y_EXTRACTOR),
            Map.entry(CategoriasPartidas.PURIFICADOR_DE_COCINA, CAMPANA_Y_EXTRACTOR),
            Map.entry(CategoriasPartidas.EXTRACTOR, CAMPANA_Y_EXTRACTOR));

    private CorteDeProducto() {
    }

    public static String familia(String categoria) {
        return categoria == null ? null : FAMILIAS.getOrDefault(categoria, categoria);
    }

    static Set<String> subs(String categoria) {
        return REGLAS.stream()
                .filter(r -> r.destino().equals(categoria) && !r.sub().isEmpty())
                .map(Regla::sub)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static CorteDeCategoria.Resultado aplicar(String original, CorteDeCategoria.Resultado partida, String nombre) {
        String categoria = partida.categoria();
        String sub = partida.subCategoria() == null ? SIN_SUB : partida.subCategoria();
        String texto = NO_ALNUM.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll(" ").trim();
        String sinPrefijo = PREFIJO_DE_VENTA.matcher(texto).replaceFirst("");
        Optional<CorteDeCategoria.Resultado> porRegla = primera(categoria, sub, sinPrefijo);
        if (porRegla.isPresent()) return porRegla.get();
        boolean yaPartida = original != null && !original.equals(categoria) && familia(original).equals(categoria);
        if (!yaPartida) return partida;
        return primera(original, SIN_SUB, sinPrefijo).orElseGet(() -> new CorteDeCategoria.Resultado(original, SIN_SUB));
    }

    private static Optional<CorteDeCategoria.Resultado> primera(String categoria, String sub, String texto) {
        return REGLAS.stream()
                .filter(r -> r.origen().equals(categoria) && (r.subOrigen() == null || r.subOrigen().equals(sub))
                        && (r.patron() == null || r.patron().matcher(texto).find()))
                .findFirst()
                .map(r -> new CorteDeCategoria.Resultado(r.destino(), r.sub()));
    }

    private static Regla regla(String origen, String patron, String destino, String sub) {
        return new Regla(origen, CUALQUIERA, Pattern.compile(patron), destino, sub);
    }

    private static Regla regla(String origen, String subOrigen, String patron, String destino, String sub) {
        return new Regla(origen, subOrigen, patron == null ? null : Pattern.compile(patron), destino, sub);
    }
}

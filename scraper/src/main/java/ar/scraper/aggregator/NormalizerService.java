package ar.scraper.aggregator;

import ar.scraper.aggregator.normalize.AmbienteDeMuebles;
import ar.scraper.aggregator.normalize.CategoryClassifier;
import ar.scraper.aggregator.normalize.GenderResolver;
import ar.scraper.aggregator.normalize.GymratTagger;
import ar.scraper.aggregator.normalize.PackQuantityDetector;
import ar.scraper.aggregator.normalize.MercaderiaDeFranquicia;
import ar.scraper.aggregator.normalize.RescateDeOtros;
import ar.scraper.aggregator.normalize.SizeNormalizer;
import ar.scraper.aggregator.normalize.SportResolver;
import ar.scraper.classification.BrandExtractor;
import ar.scraper.classification.CategoryGroups;
import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.classification.RubroResolver;
import ar.scraper.catalog.SitioCategoriaPort;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.aggregator.normalize.CorteDeCategoria;
import ar.scraper.aggregator.normalize.CorteDeProducto;
import ar.scraper.aggregator.normalize.SubcategoryResolver;
import ar.scraper.aggregator.normalize.ReubicacionPorNombre;
import ar.scraper.model.Product;
import org.springframework.stereotype.Component;

import ar.scraper.aggregator.text.AccentStripper;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import lombok.RequiredArgsConstructor;

import static ar.scraper.classification.SiteClassification.sitioKey;

@Component
@RequiredArgsConstructor
public class NormalizerService {

    private static final Set<String> SITIOS_DONDE_LA_HOJA_JUGUETE_GANA = Set.of("elmundodeljuguete");
    private static final Set<String> SITIOS_SOLO_HOGAR = Set.of("arredo", "sommiercenter");
    private static final Set<String> SITIOS_SOLO_HOGAR_Y_OBRA = Set.of("somosrex");
    private static final Set<String> CATEGORIAS_DE_OBRA_Y_HOGAR_EXTRA = Set.of("Silla", "TV y Audio", "Pantalón", "Camisa");
    private static final Set<String> OTROS_EQUIPOS_QUE_NO_CEDEN = Set.of(
            "Tablet", "Notebook", "Reloj", "Auricular", "Monitor", "TV y Audio", "PC", "Mini PC", "Consola", "Cámara",
            "Accesorio Apple", "Accesorio Gaming");
    private static final Set<String> SITIOS_DONDE_LA_HOJA_GANA = Set.of("samsung", "prestigio", "naldo", "cetrogar", "oncity", "dexter", "moov", "fravega", "tazasrayuela");
    private static final Map<String, Set<String>> CATEGORIAS_QUE_PISAN_LA_HOJA = Map.of(
            "Fuente", Set.of("Bazar"),
            "Bazar", Set.of("Termo y Botella"),
            "GPU", Set.of("Motherboard", "CPU", "RAM"),
            "Cable", Set.of("Ficha y Prolongador"),
            "Tablet", Set.of("Juguete"),
            "Juguete", Set.of("Patineta y Skate"),
            "Otros", Set.of("Artículo de Bebé", "Salud", "Librería", CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO),
            "Cámara", Set.of("Artículo de Bebé"),
            CategoriasPartidas.HIGIENE_PERSONAL, Set.of(CategoriasPartidas.CUIDADO_PERSONAL, CategoriasPartidas.REPUESTO_DE_ELECTRODOMESTICO,
                    "Desodorante", "Accesorio de Baño", "Cuidado de la Piel", "Cuidado del Cabello", "Artículo de Bebé"),
            "Monitor", Set.of("Artículo de Bebé"));
    private static final Map<String, String> GENERO_FIJO_POR_SITIO =
            Map.of("elmundodeljuguete", "infantil", "equus", "hombre", "laspepas", "mujer", "ayrun", "mujer", "lufit", "mujer",
                    "somosrex", "", "sommiercenter", "");
    private static final Set<String> SITIOS_CON_LINEA_INFANTIL = Set.of("laspepas");

    private static final Map<String, Set<String>> PALABRAS_OTROS_POR_SITIO = Map.of(
            "oneplaceworld", Set.of("hamaca", "hamacas", "combo", "combos"),
            "kingofthekongo", Set.of("tote"));
    private static final String SUPLEMENTOS = "suplementos";
    private static final Pattern NO_ES_SUPLEMENTO = Pattern.compile("\\b(?:vendas?|tinte|spray|esponja|regalo|amigo invisible|gift|toalla|pastillero|crema|alfajor)\\b");
    private static final Pattern NO_ALNUM = Pattern.compile("[^a-z0-9]+");

    private final PackQuantityDetector packQuantityDetector;
    private final CategoryClassifier categoryClassifier;
    private final BrandExtractor brandExtractor;
    private final GenderResolver genderResolver;
    private final SizeNormalizer sizeNormalizer;
    private final SubcategoryResolver subcategoryResolver;
    private final RubroResolver rubroResolver;
    private final GymratTagger gymratTagger;
    private final SportResolver sportResolver;
    private final SiteRegistry siteRegistry;
    private final SitioCategoriaPort sitioCategorias;

    private record HojasDelSitio(Map<Integer, String> categorias, Map<Integer, String> subCategorias,
                                 Map<Integer, String> rutas) {}

    public List<Product> normalizar(List<Product> productos) {
        Map<String, HojasDelSitio> hojasPorSitio = hojasDelArbolPorSitio(productos);
        return productos.stream()
                .map(p -> normalizarProducto(p, hojasPorSitio.get(p.sitio())))
                .collect(Collectors.toList());
    }

    private Map<String, HojasDelSitio> hojasDelArbolPorSitio(List<Product> productos) {
        Set<String> sitiosConArbol = productos.stream()
                .filter(p -> p.sitioCategoriaOrigenId() != null)
                .map(Product::sitio)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, HojasDelSitio> hojasPorSitio = new HashMap<>();
        for (String sitio : sitiosConArbol) {
            hojasPorSitio.put(sitio, new HojasDelSitio(sitioCategorias.categoriaPorOrigen(sitio),
                    sitioCategorias.subCategoriaPorOrigen(sitio), sitioCategorias.rutaPorOrigen(sitio)));
        }
        return hojasPorSitio;
    }

    private static String categoriaDelArbol(Product p, HojasDelSitio hojas) {
        if (hojas == null || p.sitioCategoriaOrigenId() == null) return null;
        return hojas.categorias().get(p.sitioCategoriaOrigenId());
    }

    private static String rutaDeLaHoja(Product p, HojasDelSitio hojas) {
        if (hojas == null || p.sitioCategoriaOrigenId() == null) return p.categoria();
        return hojas.rutas().getOrDefault(p.sitioCategoriaOrigenId(), p.categoria());
    }

    private static String subDeLaHoja(Product p, HojasDelSitio hojas, String categoriaDelArbol, String categoria) {
        if (hojas == null || p.sitioCategoriaOrigenId() == null || !categoria.equals(categoriaDelArbol)) return "";
        return hojas.subCategorias().getOrDefault(p.sitioCategoriaOrigenId(), "");
    }

    private static boolean hojaJugueteGana(String sitioKey, String categoriaDelArbol) {
        return SITIOS_DONDE_LA_HOJA_JUGUETE_GANA.contains(sitioKey)
                && CategoryGroups.esCategoriaJuguetes(categoriaDelArbol);
    }

    private static String soloHogar(String sitioKey, String categoria, String categoriaDelArbol) {
        boolean yObra = SITIOS_SOLO_HOGAR_Y_OBRA.contains(sitioKey);
        if (!yObra && !SITIOS_SOLO_HOGAR.contains(sitioKey)) return categoria;
        if (esDeHogarOElectro(categoria)
                || (yObra && (CategoryGroups.esCategoriaConstruccion(categoria) || CategoryGroups.esCategoriaDeporte(categoria)
                    || CATEGORIAS_DE_OBRA_Y_HOGAR_EXTRA.contains(categoria))))
            return categoria;
        return esDeHogarOElectro(categoriaDelArbol) ? categoriaDelArbol : "Otros";
    }

    private static boolean esDeHogarOElectro(String categoria) {
        return CategoryGroups.esCategoriaHogar(categoria) || CategoryGroups.esCategoriaElectrodomesticos(categoria);
    }

    private static String celularDelArbol(String sitioKey, String categoriaDelArbol, String categoria, String nombre) {
        boolean hojaGana = "Celular".equals(categoriaDelArbol) || SITIOS_DONDE_LA_HOJA_GANA.contains(sitioKey);
        return hojaGana && StringUtils.isNotBlank(categoriaDelArbol) && !OTROS_EQUIPOS_QUE_NO_CEDEN.contains(categoria)
                && !CATEGORIAS_QUE_PISAN_LA_HOJA.getOrDefault(categoriaDelArbol, Set.of()).contains(categoria)
                && !CategoryClassifier.pisaLaHoja(categoria, categoriaDelArbol)
                && !("Reloj".equals(categoriaDelArbol) && CategoryClassifier.esAccesorioDeReloj(nombre))
                ? categoriaDelArbol : categoria;
    }

    private String suplementoSiNoEsOtraCosa(String sitioKey, String nombre, String categoria) {
        if (!"Otros".equals(categoria)) return categoria;
        boolean vendeSuplementos = SUPLEMENTOS.equals(siteRegistry.rubroForzado(sitioKey)) || SUPLEMENTOS.equals(siteRegistry.rubroPorDefecto(sitioKey));
        return vendeSuplementos && !NO_ES_SUPLEMENTO.matcher(AccentStripper.strip(nombre.toLowerCase())).find() ? "Suplemento" : categoria;
    }

    private static boolean esOtrosEnSuSitio(String sitioKey, String nombre) {
        Set<String> palabras = PALABRAS_OTROS_POR_SITIO.get(sitioKey);
        if (palabras == null) return false;
        String limpio = NO_ALNUM.matcher(AccentStripper.strip(nombre.toLowerCase())).replaceAll(" ");
        return Arrays.stream(limpio.trim().split(" ")).anyMatch(palabras::contains);
    }

    private static Optional<String> generoFijo(String sitioKey, String generoScrapeado) {
        if ("infantil".equals(generoScrapeado) && SITIOS_CON_LINEA_INFANTIL.contains(sitioKey))
            return Optional.of("infantil");
        return Optional.ofNullable(GENERO_FIJO_POR_SITIO.get(sitioKey));
    }

    private String marcaDe(Product p, String nombre, String sitioKey, String categoria, String rubro) {
        if (siteRegistry.esMonomarca(sitioKey)) return siteRegistry.porKey(sitioKey).nombre();
        return StringUtils.isBlank(p.marca()) ? brandExtractor.extraer(nombre, p.sitio(), categoria, rubro) : p.marca();
    }

    private Product normalizarProducto(Product p, HojasDelSitio hojas) {
        String nombre = StringUtils.defaultString(p.nombre());
        String sitioKey       = sitioKey(p.sitio());
        String delArbol       = categoriaDelArbol(p, hojas);
        String deFranquicia   = MercaderiaDeFranquicia.objeto(sitioKey, nombre);
        String catClasificada = !deFranquicia.isEmpty() ? deFranquicia : MercaderiaDeFranquicia.resolver(sitioKey, celularDelArbol(sitioKey, delArbol, hojaJugueteGana(sitioKey, delArbol)
                ? CategoryClassifier.separarLego(delArbol, nombre)
                : esOtrosEnSuSitio(sitioKey, nombre)
                        ? "Otros"
                        : soloHogar(sitioKey, categoryClassifier.normalizarCategoria(p.categoria(), nombre, delArbol, rutaDeLaHoja(p, hojas), p.rubro()), delArbol),
                nombre), nombre);
        String catBase        = suplementoSiNoEsOtraCosa(sitioKey, nombre, RescateDeOtros.aplicar(
                ReubicacionPorNombre.aplicar(catClasificada, nombre, rutaDeLaHoja(p, hojas)), nombre, rutaDeLaHoja(p, hojas), p));
        String catFamilia     = CorteDeProducto.familia(catBase);
        String subDelNombre   = subcategoryResolver.resolver(nombre, catFamilia);
        String subBase        = subDelNombre.isEmpty() ? subDeLaHoja(p, hojas, delArbol, catFamilia) : subDelNombre;
        CorteDeCategoria.Resultado partida = CorteDeProducto.aplicar(
                catBase, CorteDeCategoria.aplicar(catFamilia, subBase, nombre), nombre);
        CorteDeCategoria.Resultado corte = AmbienteDeMuebles.aplicar(
                partida.categoria(), partida.subCategoria(), nombre, rutaDeLaHoja(p, hojas));
        String cat            = corte.categoria();
        String subCategoria   = corte.subCategoria();
        String rubro          = rubroResolver.resolver(sitioKey, cat, p.rubro(), subCategoria);
        String genero         = generoFijo(sitioKey, p.genero())
                .orElseGet(() -> genderResolver.resolver(p.genero(), nombre, cat, rubro));
        List<String> talles = sizeNormalizer.normalizar(p.talles());
        String marca          = marcaDe(p, nombre, sitioKey, cat, rubro);
        boolean gymrat        = gymratTagger.esGymrat(nombre, sitioKey, cat, rubro, marca);
        String deporte        = sportResolver.resolver(nombre, cat, rubro);
        boolean marcaPremium  = siteRegistry.esPremium(sitioKey);
        int cantidadUnidades  = packQuantityDetector.detectar(nombre, cat);

        return p.toBuilder()
                .nombre(nombre)
                .categoria(cat)
                .genero(genero)
                .talles(talles)
                .marca(marca)
                .rubro(rubro)
                .gymrat(gymrat)
                .marcaPremium(marcaPremium)
                .cantidadUnidades(cantidadUnidades)
                .subCategoria(subCategoria)
                .deporte(deporte)
                .build();
    }
}

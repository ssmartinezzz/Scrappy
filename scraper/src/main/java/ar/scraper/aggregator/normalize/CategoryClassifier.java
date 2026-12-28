package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.classification.CategoryGroups;
import org.springframework.stereotype.Component;

import org.apache.commons.lang3.StringUtils;

import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

@Component
public class CategoryClassifier {

    private static final Pattern PAR_DE_PRENDAS = Pattern.compile("^(shorts)-bermudas$");
    private static final NutricionClassifier NUTRICION = new NutricionClassifier();
    private static final BellezaClassifier BELLEZA = new BellezaClassifier();
    private static final AccesorioDeTelefonoClassifier ACCESORIO_DE_TELEFONO = new AccesorioDeTelefonoClassifier();

    private static final FamiliaClassifier[] FAMILIAS_DE_TIEMPO_LIBRE = {
        new LineasDeJuguetesClassifier(),
        new CamarasClassifier(),
        new BicicletasClassifier(),
        new FitnessClassifier(),
        new CanchaClassifier(),
        new KayakClassifier(),
        new ColeccionablesClassifier(),
        new LibrosClassifier(),
        new GamingClassifier(),
        new JuguetesClassifier()
    };

    private static final FamiliaClassifier[] FAMILIAS_EN_ORDEN = {
        new CelularClassifier(),
        new PiletaClassifier(),
        new AutomotorClassifier(),
        new ParrillaClassifier(),
        new CampingClassifier(),
        new MascotasClassifier(),
        new JardinClassifier(),
        new BazarCocinaClassifier(),
        new SaludClassifier(),
        new ElectrodomesticosClassifier(),
        new HogarClassifier(),
        new ConstruccionClassifier(),
        new InstalacionesClassifier(),
        new HerramientasClassifier(),
        new FerreteriaClassifier(),
        new BanoCocinaClassifier(),
        new MueblesClassifier(),
        new OrganizacionHogarClassifier(),
        new TextilDecoClassifier(),
        new NutricionTempranaClassifier(NUTRICION),
        new OficinaClassifier(),
        new EcosistemaAppleClassifier(),
        new TechClassifier(),
        new AccesorioSueltoClassifier(),
        new TrajeDeportivoClassifier(),
        new ConjuntoClassifier(),
        new EquipamientoDeportivoClassifier(),
        new CalzadoClassifier(),
        new IndumentariaClassifier(),
        NUTRICION,
        new AccesoriosClassifier(),
        new CalzadoPorModeloClassifier(),
        new BebeClassifier(),
        new LibreriaClassifier(),
        texto -> texto.contiene(" figure ") ? "Figura Coleccionable" : ""
    };

    public String normalizarCategoria(String raw, String nombre) {
        return normalizarCategoria(raw, nombre, null);
    }

    public String normalizarCategoria(String raw, String nombre, String categoriaDelArbol) {
        return normalizarCategoria(raw, nombre, categoriaDelArbol, raw, null);
    }

    public String normalizarCategoria(String raw, String nombre, String categoriaDelArbol, String hoja, String rubro) {
        UnaryOperator<String> prenda = PrendaLider.aplicaA(rubro)
            ? categoria -> PrendaLider.reconciliar(categoria, nombre, hoja)
            : UnaryOperator.identity();
        return separarCasaca(separarLego(resolverCategoria(raw, nombre, categoriaDelArbol, prenda), nombre), nombre);
    }

    private static String separarCasaca(String categoria, String nombre) {
        if ("Remera".equals(categoria) && StringUtils.isNotBlank(nombre)
                && LiderDeNombreReglas.esCamisetaDeEquipo(TextoClasificable.de(nombre))) return "Casaca";
        return categoria;
    }

    public static String separarLego(String categoria, String nombre) {
        if ("Juguete".equals(categoria) && StringUtils.isNotBlank(nombre)
                && TextoClasificable.de(nombre).contiene(GarmentTaxonomy.KW_LEGO)) return "LEGO";
        return categoria;
    }

    public static boolean pisaLaHoja(String categoria, String categoriaDelArbol) {
        return ObjetosPropiosReglas.CATEGORIAS.contains(categoria) && !CategoryGroups.esCategoriaJuguetes(categoriaDelArbol);
    }

    public static boolean esAccesorioDeReloj(String nombre) {
        return StringUtils.isNotBlank(nombre) && RelojReglas.esAccesorio(TextoClasificable.de(nombre));
    }

    private String resolverCategoria(String raw, String nombre, String categoriaDelArbol, UnaryOperator<String> prenda) {
        String fromName = clasificar(nombre);
        if (!fromName.isEmpty()) fromName = prenda.apply(fromName);
        if (CategoryGroups.esCategoriaBelleza(fromName) && StringUtils.isNotBlank(categoriaDelArbol)
                && !CategoryGroups.esCategoriaBelleza(categoriaDelArbol)
                && !SaludClassifier.CATEGORIA.equals(fromName)) return categoriaDelArbol;
        if (!fromName.isEmpty()) return fromName;

        if (StringUtils.isNotBlank(categoriaDelArbol)) return porAparato(categoriaDelArbol, nombre);

        if (StringUtils.isNotBlank(raw)) {
            String fromRaw = clasificar(PAR_DE_PRENDAS.matcher(raw).replaceFirst("$1"));
            if (!fromRaw.isEmpty()) return prenda.apply(fromRaw);
            String cleaned = raw.replaceAll("(?i)\\b(vcp|sporting|vaypol|freres|batuk|city|bulks|"
                           + "midway|tussy|bullbenny|dcshoes|eldon|entreno|fuark)\\b", "")
                           .replaceAll("[>|/\\\\]+", " ")
                           .replaceAll("\\s{2,}", " ")
                           .trim();
            String alias = CategoryAliases.canonical(cleaned.split("\\s+")[0]);
            if (alias != null) return alias;
        }
        if (StringUtils.isNotBlank(nombre)) {
            String accesorio = ACCESORIO_DE_TELEFONO.clasificar(TextoClasificable.de(nombre));
            if (!accesorio.isEmpty()) return accesorio;
        }
        String aparato = CuidadoPersonalReglas.clasificar(nombre);
        if (!aparato.isEmpty()) return aparato;
        String porPrenda = prenda.apply("");
        if (!porPrenda.isEmpty()) return porPrenda;
        if (StringUtils.isBlank(raw) && TextoClasificable.tieneIndicadorPeso(nombre)) return "Alimentos";
        return "Otros";
    }

    private static String porAparato(String categoriaDelArbol, String nombre) {
        if (!"Otros".equals(categoriaDelArbol) && !CategoriasPartidas.HIGIENE_PERSONAL.equals(categoriaDelArbol)) return categoriaDelArbol;
        String aparato = CuidadoPersonalReglas.clasificar(nombre);
        return aparato.isEmpty() ? categoriaDelArbol : aparato;
    }

    private String clasificar(String texto) {
        if (StringUtils.isBlank(texto)) return "";
        TextoClasificable clasificable = TextoClasificable.de(texto);
        if (clasificable.contiene(GarmentTaxonomy.KW_FUNKO)) return "Juguete";
        String objeto = ObjetosPropiosReglas.categoria(clasificable);
        if (!objeto.isEmpty()) return objeto;
        String porLider = LiderDeNombreReglas.categoria(clasificable);
        if (!porLider.isEmpty()) return porLider;
        if (clasificable.contiene(GarmentTaxonomy.KW_LLAVERO)
                && !clasificable.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_LLAVERO_VETO_LIDER)
                && !clasificable.contiene(GarmentTaxonomy.KW_LLAVERO_VETO))
            return "Llavero";
        if (BebeClassifier.reclamaAntesDeLasFamilias(clasificable)) return BebeClassifier.CATEGORIA;
        if (MousepadReglas.reclamaAntesDeLasFamilias(clasificable)) return MousepadReglas.CATEGORIA;
        String tiempoLibre = primeraCategoria(FAMILIAS_DE_TIEMPO_LIBRE, clasificable);
        if (!tiempoLibre.isEmpty()) return tiempoLibre;
        if (clasificable.lideraSinVeto(GarmentTaxonomy.KW_BIJOUTERIE_LIDER, GarmentTaxonomy.KW_BIJOUTERIE_VETO))
            return "Bijouterie";
        String belleza = BELLEZA.clasificar(clasificable);
        if (!belleza.isEmpty()) return belleza;
        if (BebidaReglas.esListaParaTomar(clasificable)) return BebidaReglas.CATEGORIA;
        if (clasificable.lideraSinVeto(GarmentTaxonomy.KW_LUMINARIA_LIDER, GarmentTaxonomy.KW_LUMINARIA_VETO))
            return "Iluminación";
        if (clasificable.lideraSinVeto(GarmentTaxonomy.KW_ALMOHADA_LIDER, GarmentTaxonomy.KW_ALMOHADA_VETO))
            return "Ropa de Cama";
        if (clasificable.contiene(GarmentTaxonomy.KW_GEL_ENERGETICO)) return "Suplemento";
        if (NonTextileGuard.esClaramenteNoTextil(texto)) return LibreriaClassifier.esDeLibreria(clasificable) ? LibreriaClassifier.CATEGORIA : "";
        return primeraCategoria(FAMILIAS_EN_ORDEN, clasificable);
    }

    private static String primeraCategoria(FamiliaClassifier[] familias, TextoClasificable clasificable) {
        for (FamiliaClassifier familia : familias) {
            String categoria = familia.clasificar(clasificable);
            if (!categoria.isEmpty()) return categoria;
        }
        return "";
    }
}

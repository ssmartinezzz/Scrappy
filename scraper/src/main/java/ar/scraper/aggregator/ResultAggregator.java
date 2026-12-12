package ar.scraper.aggregator;

import ar.scraper.catalog.ClasificacionBloqueada;
import ar.scraper.catalog.Facets;
import ar.scraper.catalog.IndexadorDeAtributos;
import ar.scraper.catalog.Normalizacion;
import ar.scraper.catalog.ProductPort;
import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.ml.MlOutputLiviano;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.ml.SegmentosStatsJson;
import ar.scraper.ml.FinanciacionEnricher;
import ar.scraper.ml.MlEnricher;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.SenalEnricher;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.ScrapeResult;
import ar.scraper.model.promo.PromoFinanciacion;
import ar.scraper.model.promo.PromosDeCorrida;
import ar.scraper.model.promo.PromosDelSitio;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class ResultAggregator {

    private static final Logger LOG = LoggerFactory.getLogger(ResultAggregator.class);

    private final NormalizerService    normalizer;
    private final PythonRunner         pythonRunner;
    private final MlEnricher           mlEnricher;
    private final SenalEnricher        senalEnricher;
    private final FinanciacionEnricher financiacionEnricher;
    private final MlOutputPort         mlOutput;
    private final CategoriaStatsPort   categoriaStats;
    private final ProductPort          productos;
    private final RegistroDeExtractoresDeAtributos extractoresDeAtributos;
    private final IndexadorDeAtributos indexadorDeAtributos;

    public ResultAggregator(NormalizerService normalizer, PythonRunner pythonRunner, MlEnricher mlEnricher,
                            SenalEnricher senalEnricher, FinanciacionEnricher financiacionEnricher,
                            MlOutputPort mlOutput, CategoriaStatsPort categoriaStats, ProductPort productos) {
        this(normalizer, pythonRunner, mlEnricher, senalEnricher, financiacionEnricher, mlOutput,
                categoriaStats, productos, RegistroDeExtractoresDeAtributos.porDefecto());
    }

    public ResultAggregator(NormalizerService normalizer, PythonRunner pythonRunner, MlEnricher mlEnricher,
                            SenalEnricher senalEnricher, FinanciacionEnricher financiacionEnricher,
                            MlOutputPort mlOutput, CategoriaStatsPort categoriaStats, ProductPort productos,
                            RegistroDeExtractoresDeAtributos extractoresDeAtributos) {
        this(normalizer, pythonRunner, mlEnricher, senalEnricher, financiacionEnricher, mlOutput,
                categoriaStats, productos, extractoresDeAtributos, IndexadorDeAtributos.inerte());
    }

    @Autowired
    public ResultAggregator(NormalizerService normalizer, PythonRunner pythonRunner, MlEnricher mlEnricher,
                            SenalEnricher senalEnricher, FinanciacionEnricher financiacionEnricher,
                            MlOutputPort mlOutput, CategoriaStatsPort categoriaStats, ProductPort productos,
                            RegistroDeExtractoresDeAtributos extractoresDeAtributos,
                            IndexadorDeAtributos indexadorDeAtributos) {
        this.normalizer = normalizer;
        this.pythonRunner = pythonRunner;
        this.mlEnricher = mlEnricher;
        this.senalEnricher = senalEnricher;
        this.financiacionEnricher = financiacionEnricher;
        this.mlOutput = mlOutput;
        this.categoriaStats = categoriaStats;
        this.productos = productos;
        this.extractoresDeAtributos = extractoresDeAtributos;
        this.indexadorDeAtributos = indexadorDeAtributos;
    }

    private volatile JsonNode lastMlOutput     = null;
    private volatile int      lastCatRefinadas = 0;

    public JsonNode             getLastMlOutput()    { return lastMlOutput; }
    public void                 setLastMlOutput(JsonNode n) { lastMlOutput = MlOutputLiviano.aligerar(n); }
    public void                 clearMlOutput()      { this.lastMlOutput = null; }
    public int                  getLastCatRefinadas(){ return lastCatRefinadas; }
    public MlEnricher           getMlEnricher()      { return mlEnricher; }
    public PythonRunner         getPythonRunner()    { return pythonRunner; }
    public FinanciacionEnricher financiacionEnricher() { return financiacionEnricher; }

    public record ExtractionStats(String sitio, int total, int valid, int misses) {}

    public record AggregatedResult(
            List<Product>                productos,
            Map<String, Integer>         conteoPorSitio,
            Map<String, String>          erroresPorSitio,
            Facets                       facets,
            double                       minPrecio,
            double                       maxPrecio,
            Map<String, ExtractionStats> statsPorSitio
    ) {
        public AggregatedResult(List<Product> productos, Map<String, Integer> conteoPorSitio,
                                Map<String, String> erroresPorSitio, Facets facets,
                                double minPrecio, double maxPrecio) {
            this(productos, conteoPorSitio, erroresPorSitio, facets, minPrecio, maxPrecio, Map.of());
        }
    }

    private static boolean isValid(Product p) {
        return p.precio() > 0
                && StringUtils.isNotBlank(p.url());
    }

    private record ValidationResult(
            Map<String, Integer>         conteo,
            Map<String, String>          errores,
            Map<String, ExtractionStats> stats,
            int                          validos
    ) {}

    private record MlPipelineResult(
            List<Product>       enriquecidos,
            Map<String, String> categoriaPrevia,
            JsonNode            mlLiviano
    ) {}

    private static Set<String> sitiosParciales(List<ScrapeResult> resultados) {
        return resultados.stream()
                .filter(r -> StringUtils.isNotBlank(r.error()) && !r.productos().isEmpty())
                .map(ScrapeResult::sitio)
                .collect(Collectors.toSet());
    }

    static PromosDeCorrida promosDe(List<ScrapeResult> resultados) {
        Map<String, List<PromoFinanciacion>> delSitio = new LinkedHashMap<>();
        Set<String> leidos = new LinkedHashSet<>();
        for (ScrapeResult r : resultados) {
            PromosDelSitio p = r.promosDelSitio();
            if (!p.leido() || StringUtils.isNotBlank(r.error())) continue;
            leidos.add(r.sitio());
            if (!p.promos().isEmpty()) delSitio.put(r.sitio(), p.promos());
        }
        return new PromosDeCorrida(delSitio, leidos);
    }

    private void persistirProductos(List<Product> enriquecidos, ar.scraper.scrape.CorridaEnCurso corrida,
                                    List<ScrapeResult> resultados, JsonNode mlLiviano) {
        PromosDeCorrida promos = promosDe(resultados);
        Map<String, SegmentoStats> segmentosStats = SegmentosStatsJson.de(mlLiviano == null ? null : mlLiviano.path("segmentosStats"));
        if (!segmentosStats.isEmpty()) {
            productos.upsertProductos(enriquecidos, corrida, sitiosParciales(resultados), promos, segmentosStats);
        } else if (promos.esVacio() && enriquecidos.stream().allMatch(p -> p.promos().isEmpty())) {
            productos.upsertProductos(enriquecidos, corrida, sitiosParciales(resultados));
        } else {
            productos.upsertProductos(enriquecidos, corrida, sitiosParciales(resultados), promos);
        }
    }

    public AggregatedResult agregar(List<ScrapeResult> resultados, boolean forceRetrain) {
        return agregar(resultados, forceRetrain, null);
    }

    public AggregatedResult agregar(List<ScrapeResult> resultados, boolean forceRetrain,
                                    ar.scraper.scrape.CorridaEnCurso corrida) {
        ValidationResult validacion = validarYContar(resultados);

        List<Product> enriquecidos = enriquecerYPersistir(resultados, corrida);

        List<Product> conFinanciacion = enriquecerSenalYFinanciacion(enriquecidos);

        AggregatedResult resultado = resultado(conFinanciacion, validacion.conteo(), validacion.errores(),
                validacion.stats());

        LOG.info("Agregacion: {} brutos -> {} unicos (normalizado+ML)", validacion.validos(), conFinanciacion.size());

        LOG.info("[AGG] Lanzando entrenamiento del modelo en background...");
        pythonRunner.entrenarEnBackground(forceRetrain);

        return resultado;
    }

    private List<Product> enriquecerYPersistir(List<ScrapeResult> resultados,
                                               ar.scraper.scrape.CorridaEnCurso corrida) {
        MlPipelineResult pipeline = ejecutarPipelineMl(resultados);

        persistirCategoriasRefinadas(pipeline.categoriaPrevia(), pipeline.enriquecidos());

        persistirProductos(pipeline.enriquecidos(), corrida, resultados, pipeline.mlLiviano());
        mlOutput.guardarMlOutput(pipeline.mlLiviano());
        persistirStatsDePrecio(pipeline.mlLiviano());

        return pipeline.enriquecidos();
    }

    public void persistirStatsDePrecio(com.fasterxml.jackson.databind.JsonNode ml) {
        if (ml == null) return;
        if (!ml.path("categoriaStats").isMissingNode())
            categoriaStats.guardarCategoriaStats(ml.path("categoriaStats"));
    }

    private ValidationResult validarYContar(List<ScrapeResult> resultados) {
        Map<String, Integer>         conteo  = new LinkedHashMap<>();
        Map<String, String>          errores = new LinkedHashMap<>();
        Map<String, ExtractionStats> stats   = new LinkedHashMap<>();
        int                          validos = 0;

        for (ScrapeResult r : resultados) {
            int valid  = (int) r.productos().stream().filter(ResultAggregator::isValid).count();
            int misses = r.productos().size() - valid;
            conteo.put(r.sitio(), r.productos().size());
            stats.put(r.sitio(), new ExtractionStats(r.sitio(), r.productos().size(), valid, misses));
            if (misses > 0)
                LOG.warn("[METRICS] {}: {}/{} válidos ({} misses)", r.sitio(), valid, r.productos().size(), misses);
            if (!r.exitoso()) errores.put(r.sitio(), r.error());
            validos += valid;
        }

        return new ValidationResult(conteo, errores, stats, validos);
    }

    private static List<Product> productosValidos(List<ScrapeResult> resultados) {
        List<Product> todos = new ArrayList<>();
        for (ScrapeResult r : resultados)
            r.productos().stream().filter(ResultAggregator::isValid).forEach(todos::add);
        return todos;
    }

    private List<Product> deduplicarYOrdenar(List<Product> todos) {
        Map<String, Product> deduped = new LinkedHashMap<>();
        for (Product p : todos) {
            String key = p.sitio() + "||" + p.nombre().toLowerCase().trim();
            deduped.putIfAbsent(key, p);
        }
        return deduped.values().stream()
                .sorted(Comparator.comparingDouble(Product::precio))
                .collect(Collectors.toList());
    }

    private MlPipelineResult ejecutarPipelineMl(List<ScrapeResult> resultados) {
        Map<String, ClasificacionBloqueada> bloqueos = productos.cargarClasificacionBloqueada();

        List<Product> normalizados = normalizarYBloquear(resultados, bloqueos);

        LOG.info("[AGG] Ejecutando pipeline ML (esto puede tomar hasta 2 minutos)...");
        JsonNode mlOut  = pythonRunner.ejecutarEscribiendo(mlEnricher.productosParaMl(conAtributos(normalizados)));
        LOG.info("[AGG] Pipeline ML completado.");
        JsonNode mlLiviano = MlOutputLiviano.aligerar(mlOut);
        lastMlOutput = mlLiviano;

        List<Product> enriquecidos = conAtributos(aplicarBloqueos(mlEnricher.enriquecer(normalizados, mlOut), bloqueos));

        return new MlPipelineResult(enriquecidos, categoriaPorUrl(normalizados), mlLiviano);
    }

    private List<Product> normalizarYBloquear(List<ScrapeResult> resultados,
                                              Map<String, ClasificacionBloqueada> bloqueos) {
        List<Product> sorted = deduplicarYOrdenar(conNombreGuardado(productosValidos(resultados)));
        return aplicarBloqueos(normalizer.normalizar(sorted), bloqueos);
    }

    List<Product> conNombreGuardado(List<Product> todos) {
        List<String> urls = todos.stream().filter(Product::nombreProvisional).map(Product::url)
                .filter(StringUtils::isNotBlank).distinct().toList();
        if (urls.isEmpty()) return todos;
        Map<String, String> guardados = new HashMap<>();
        try {
            for (Product g : productos.cargarProductosPorUrl(urls)) guardados.putIfAbsent(g.url(), g.nombre());
        } catch (Exception e) {
            LOG.warn("[AGG] No se pudieron leer los nombres guardados de {} filas, quedan los de la API: {}",
                    urls.size(), e.getMessage());
            guardados.clear();
        }
        List<Product> out = new ArrayList<>(todos.size());
        for (Product p : todos) {
            if (!p.nombreProvisional()) {
                out.add(p);
                continue;
            }
            String nombre = guardados.get(p.url());
            out.add(p.toBuilder().nombre(StringUtils.defaultIfBlank(nombre, p.nombre())).nombreProvisional(false).build());
        }
        return out;
    }

    private static Map<String, String> categoriaPorUrl(List<Product> productos) {
        Map<String, String> categorias = new HashMap<>();
        for (Product p : productos)
            if (StringUtils.isNotBlank(p.url()))
                categorias.put(p.url(), StringUtils.defaultString(p.categoria()));
        return categorias;
    }

    public List<Product> conAtributos(List<Product> productos) {
        List<Product> out = new ArrayList<>(productos.size());
        for (Product p : productos) out.add(p.toBuilder().atributos(extractoresDeAtributos.extraer(p)).build());
        return out;
    }

    static List<Product> aplicarBloqueos(List<Product> productos, Map<String, ClasificacionBloqueada> bloqueos) {
        if (bloqueos == null || bloqueos.isEmpty() || productos == null || productos.isEmpty()) {
            return productos;
        }
        List<Product> result = new ArrayList<>(productos.size());
        for (Product p : productos) {
            ClasificacionBloqueada c = p.url() != null ? bloqueos.get(p.url()) : null;
            if (c == null) {
                result.add(p);
                continue;
            }
            result.add(p.toBuilder()
                    .categoria(c.categoria())
                    .genero(c.genero())
                    .marca(c.marca())
                    .rubro(c.rubro())
                    .subCategoria(c.subCategoria())
                    .build());
        }
        return result;
    }

    private void persistirCategoriasRefinadas(Map<String, String> catOriginal, List<Product> enriquecidos) {
        int catRefinadas = 0;
        for (Product p : enriquecidos) {
            String pid = p.url();
            if (StringUtils.isBlank(pid)) continue;
            String antes = catOriginal.get(pid);
            String ahora = StringUtils.defaultString(p.categoria());
            if (antes != null && !ahora.equals(antes)) {
                try { productos.actualizarCategoria(pid, ahora); catRefinadas++; }
                catch (Exception ignored) {}
            }
        }
        lastCatRefinadas = catRefinadas;
        LOG.info("[ML] Categorías persistidas en DB: {}", catRefinadas);
    }

    private List<Product> enriquecerSenalYFinanciacion(List<Product> enriquecidos) {
        List<Product> conSenal = senalEnricher.enriquecer(enriquecidos);
        return financiacionEnricher.enriquecer(conSenal);
    }

    public AggregatedResult agregar(List<ScrapeResult> resultados) {
        return agregar(resultados, false);
    }

    public static Facets calcularFacets(List<Product> productos) {
        return FacetCalculator.calcular(productos);
    }

    public List<Product> normalizarSolo(List<Product> productos) {
        return normalizer.normalizar(conNombreGuardado(productos));
    }

    public List<Product> normalizarParaUpsertParcial(List<Product> productos) {
        return conAtributos(normalizarSolo(productos));
    }

    private List<Product> conHojaDelSitio(List<Product> cargados) {
        Map<String, Integer> origenes = productos.origenDeCategoriaDelSitioPorUrl();
        if (origenes == null || origenes.isEmpty()) return cargados;
        return cargados.stream()
                .map(p -> origenes.containsKey(p.url())
                        ? p.toBuilder().sitioCategoriaOrigenId(origenes.get(p.url())).build()
                        : p)
                .collect(Collectors.toList());
    }

    public Map<String, Integer> renormalizarCatalogo() {
        List<Product> actuales      = productos.cargarProductos();
        List<Product> renormalizados = normalizer.normalizar(conHojaDelSitio(actuales));
        Map<String, ClasificacionBloqueada> bloqueos = productos.cargarClasificacionBloqueada();

        int totalRevisados   = 0;
        int categoriaCambiada = 0;
        int marcaCambiada     = 0;
        int rubroCambiado     = 0;
        int escriturasOmitidasPorBloqueo = 0;

        List<Normalizacion> aEscribir = new ArrayList<>();

        int n = Math.min(actuales.size(), renormalizados.size());
        for (int i = 0; i < n; i++) {
            Product antes  = actuales.get(i);
            Product ahora  = renormalizados.get(i);
            if (antes.url() == null || !antes.url().equals(ahora.url())) continue;

            totalRevisados++;
            String catAhora = StringUtils.defaultString(ahora.categoria());
            String marcaAhora = StringUtils.defaultString(ahora.marca());
            String genAhora = StringUtils.defaultString(ahora.genero());
            String subCatAhora = StringUtils.defaultString(ahora.subCategoria());
            String rubroAhora = StringUtils.defaultString(ahora.rubro());
            List<String> tallesAntes = antes.talles() != null ? antes.talles() : List.of();
            List<String> tallesAhora = ahora.talles() != null ? ahora.talles() : List.of();

            boolean catCambio    = !StringUtils.defaultString(antes.categoria()).equals(catAhora);
            boolean marcaCambio  = !StringUtils.defaultString(antes.marca()).equals(marcaAhora);
            boolean genCambio    = !StringUtils.defaultString(antes.genero()).equals(genAhora);
            boolean subCatCambio = !StringUtils.defaultString(antes.subCategoria()).equals(subCatAhora);
            boolean rubroCambio  = !StringUtils.defaultString(antes.rubro()).equals(rubroAhora);
            boolean tallesCambio = !tallesAntes.equals(tallesAhora);
            boolean deporteNuevo = StringUtils.isBlank(antes.deporte()) && StringUtils.isNotBlank(ahora.deporte());

            if (catCambio)   categoriaCambiada++;
            if (marcaCambio) marcaCambiada++;
            if (rubroCambio) rubroCambiado++;

            if (catCambio || marcaCambio || genCambio || tallesCambio || subCatCambio || rubroCambio || deporteNuevo) {
                if (bloqueos != null && bloqueos.containsKey(ahora.url())) {
                    escriturasOmitidasPorBloqueo++;
                    continue;
                }
                aEscribir.add(new Normalizacion(ahora.url(), catAhora, marcaAhora, genAhora,
                        tallesCambio ? tallesAhora : null, subCatAhora, rubroAhora,
                        deporteNuevo ? ahora.deporte() : null));
            }
        }

        Set<String> actualizadas = productos.actualizarNormalizaciones(aEscribir);
        int escriturasIntentadas = aEscribir.size();
        int escriturasFallidas = 0;
        for (Normalizacion f : aEscribir) {
            if (actualizadas.contains(f.url())) continue;
            if (productos.estaBloqueado(f.url())) escriturasOmitidasPorBloqueo++;
            else escriturasFallidas++;
        }
        int escriturasAplicadas = actualizadas.size();
        int atributosEscritos = reindexarAtributos(actuales, renormalizados, bloqueos);

        LOG.info("[RENORM] Catálogo re-normalizado: {} revisados, {} con categoría cambiada, {} con marca cambiada, "
                + "{} con rubro cambiado — {}/{} escrituras aplicadas, {} sin fila, {} omitidas por bloqueo",
                totalRevisados, categoriaCambiada, marcaCambiada, rubroCambiado,
                escriturasAplicadas, escriturasIntentadas, escriturasFallidas, escriturasOmitidasPorBloqueo);

        Map<String, Integer> resultado = new LinkedHashMap<>();
        resultado.put("totalRevisados", totalRevisados);
        resultado.put("categoriaCambiada", categoriaCambiada);
        resultado.put("marcaCambiada", marcaCambiada);
        resultado.put("rubroCambiado", rubroCambiado);
        resultado.put("escriturasIntentadas", escriturasIntentadas);
        resultado.put("escriturasAplicadas", escriturasAplicadas);
        resultado.put("escriturasFallidas", escriturasFallidas);
        resultado.put("escriturasOmitidasPorBloqueo", escriturasOmitidasPorBloqueo);
        resultado.put("atributosEscritos", atributosEscritos);
        return resultado;
    }

    private int reindexarAtributos(List<Product> actuales, List<Product> renormalizados,
                                   Map<String, ClasificacionBloqueada> bloqueos) {
        try {
            Map<String, Atributos> previos = new HashMap<>();
            for (Product p : actuales) if (p.url() != null) previos.put(p.url(), p.atributos());
            List<Product> cambiados = conAtributos(aplicarBloqueos(renormalizados, bloqueos)).stream()
                    .filter(p -> p.url() != null && !p.atributos().equals(previos.get(p.url())))
                    .toList();
            return indexadorDeAtributos.indexar(cambiados);
        } catch (Exception e) {
            LOG.error("[RENORM] La re-normalizacion se escribio pero no se pudieron recalcular los atributos: {}",
                    e.getMessage(), e);
            return 0;
        }
    }

    public AggregatedResult fromDB(List<Product> productos) {
        List<Product> conSenal = senalEnricher.enriquecer(productos);
        List<Product> conFinanciacion = financiacionEnricher.enriquecer(conSenal);
        return snapshot(conFinanciacion);
    }

    public AggregatedResult fromDBParcial(List<Product> productos,
                                          AggregatedResult previo,
                                          Set<String> urlsRefrescadas) {
        if (productos == null || productos.isEmpty()) return fromDB(List.of());
        if (previo == null || previo.productos() == null || urlsRefrescadas == null)
            return fromDB(productos);

        Map<String, Product> anteriorPorUrl = new HashMap<>();
        for (Product p : previo.productos())
            if (StringUtils.isNotBlank(p.url())) anteriorPorUrl.putIfAbsent(p.url(), p);

        List<Product>  resultado   = new ArrayList<>(Collections.nCopies(productos.size(), null));
        List<Integer>  posiciones  = new ArrayList<>();
        List<Product>  aEnriquecer = new ArrayList<>();

        for (int i = 0; i < productos.size(); i++) {
            Product p = productos.get(i);
            Product anterior = StringUtils.isNotBlank(p.url())
                    ? anteriorPorUrl.get(p.url()) : null;
            if (anterior == null || urlsRefrescadas.contains(p.url())) {
                posiciones.add(i);
                aEnriquecer.add(p);
            } else {
                resultado.set(i, conSenales(p, anterior.senal(), anterior.finan()));
            }
        }

        List<Product> frescos = financiacionEnricher.enriquecer(senalEnricher.enriquecer(aEnriquecer));
        if (frescos == null || frescos.size() != aEnriquecer.size()) {
            LOG.warn("[PARCIAL] El enricher devolvió {} productos para {} pedidos — " +
                     "refresco completo por seguridad",
                     frescos == null ? 0 : frescos.size(), aEnriquecer.size());
            return fromDB(productos);
        }
        for (int k = 0; k < posiciones.size(); k++) resultado.set(posiciones.get(k), frescos.get(k));

        LOG.debug("[PARCIAL] {} productos re-enriquecidos de {} en catálogo",
                aEnriquecer.size(), productos.size());
        return snapshot(resultado);
    }

    public AggregatedResult fusionarRefrescados(AggregatedResult previo, Set<String> urlsRefrescadas,
                                                List<Product> frescos) {
        List<Product> enriquecidos = financiacionEnricher.enriquecer(senalEnricher.enriquecer(frescos));
        if (enriquecidos == null || enriquecidos.size() != frescos.size()) {
            throw new IllegalStateException("El enricher devolvió "
                    + (enriquecidos == null ? 0 : enriquecidos.size()) + " productos para "
                    + frescos.size() + " pedidos");
        }
        List<Product> nuevos = new ArrayList<>(enriquecidos);
        nuevos.sort(Comparator.comparingDouble(Product::precio));

        List<Product> anteriores = previo.productos();
        List<Product> fusionado = new ArrayList<>(anteriores.size() + nuevos.size());
        int j = 0;
        for (Product p : anteriores) {
            if (StringUtils.isBlank(p.url()) || urlsRefrescadas.contains(p.url())) continue;
            while (j < nuevos.size() && nuevos.get(j).precio() < p.precio()) fusionado.add(nuevos.get(j++));
            fusionado.add(p);
        }
        while (j < nuevos.size()) fusionado.add(nuevos.get(j++));
        return snapshot(fusionado);
    }

    private AggregatedResult snapshot(List<Product> conFinanciacion) {
        Map<String, Integer> conteo = new LinkedHashMap<>();
        conFinanciacion.forEach(p -> conteo.merge(p.sitio(), 1, Integer::sum));
        return resultado(conFinanciacion, conteo, Map.of(), Map.of());
    }

    private AggregatedResult resultado(List<Product> conFinanciacion, Map<String, Integer> conteo,
            Map<String, String> errores, Map<String, ExtractionStats> stats) {
        Facets facets = calcularFacets(conFinanciacion);
        double minP = conFinanciacion.isEmpty() ? 0 : conFinanciacion.get(0).precio();
        double maxP = conFinanciacion.isEmpty() ? 0 : conFinanciacion.get(conFinanciacion.size()-1).precio();
        return new AggregatedResult(conFinanciacion, conteo, errores, facets, minP, maxP, stats);
    }

    private static Product conSenales(Product p, Product.SenalCompra senal, Product.SenalFinanciacion finan) {
        return p.toBuilder()
                .senal(senal)
                .finan(finan)
                .build();
    }
}

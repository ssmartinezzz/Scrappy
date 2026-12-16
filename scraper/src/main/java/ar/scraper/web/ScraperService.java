package ar.scraper.web;

import ar.scraper.aggregator.CatalogSnapshotPort;
import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.catalog.CatalogoActualizado;
import ar.scraper.catalog.ProductPort;
import ar.scraper.catalog.UpsertStats;
import ar.scraper.tipoproducto.RegistroDeResolutoresDeTipo;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.classification.SiteClassification;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.classification.SitiosPort;
import ar.scraper.scrape.ScrapeRunPort;
import ar.scraper.scrape.UltimaCorrida;
import ar.scraper.scrape.ScraperStatus;
import ar.scraper.scrape.StatusEvent;
import ar.scraper.scrape.StatusEvents;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.config.ScraperConfig;
import ar.scraper.health.SiteYieldGuard;
import ar.scraper.model.Product;
import ar.scraper.model.ScrapeResult;
import ar.scraper.catalog.IndexadorDeAtributos;
import ar.scraper.scrapers.BaseScraper;
import ar.scraper.scrapers.BrowserCrashedException;
import ar.scraper.scrapers.ScraperFactory;
import com.microsoft.playwright.Playwright;
import com.opencsv.CSVWriter;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

@Service
public class ScraperService implements CatalogSnapshotPort {

    private static final Logger LOG     = LoggerFactory.getLogger(ScraperService.class);
    private static final RegistroDeResolutoresDeTipo TIPOS = RegistroDeResolutoresDeTipo.porDefecto();
    private static final Logger RUN_LOG = LoggerFactory.getLogger("ar.scraper.run");

    private static final int TIMEOUT_POR_SITIO_S = 600;

    private static final long POLL_GRANULARIDAD_MS = 5_000;

    private static final long GRACIA_SITIO_MS = 2_000;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScraperConfig    config;
    private final ResultAggregator aggregator;

    private final AtomicReference<ScraperStatus> status =
            new AtomicReference<>(ScraperStatus.IDLE);
    private final AtomicReference<String> statusMsg =
            new AtomicReference<>("Listo");

    private volatile ProgressData progressData = null;
    private volatile AggregatedResult lastResult = null;
    private volatile AggregatedResult servedResult = null;
    private volatile java.util.Optional<java.time.Instant> cotaDeLectura =
            java.util.Optional.empty();
    private volatile int ultimasCategoriasRefinadas = 0;
    private volatile boolean forceRetrain = false;
    private volatile boolean renormalizando = false;
    private volatile boolean recargaPendiente = false;

    private final java.util.concurrent.atomic.AtomicBoolean cancelado =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private final ParadaDeCorrida parada = new ParadaDeCorrida();

    private final java.util.Set<Playwright> playwrightsVivos =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final Object catalogLock = new Object();

    private final List<SitioExtra> sitiosExtras = new ArrayList<>();

    private final ScrapeRunPort scrapeRun;
    private final SitiosPort sitios;
    private final MlOutputPort mlOutput;
    private final SiteRegistry siteRegistry;
    private final ProductPort productos;
    private final IndexadorDeAtributos indexadorDeAtributos;

    public record RunState(long runId, java.util.UUID scrapeUuid, java.time.Instant startedAt) {}

    private final java.util.concurrent.atomic.AtomicReference<RunState> runState =
            new java.util.concurrent.atomic.AtomicReference<>();

    public RunState getRunState() { return runState.get(); }

    private final ApplicationEventPublisher eventos;
    private final StatusEvents bus;
    private final AtomicLong snapshotVersion = new AtomicLong();
    private final AtomicReference<AggregatedResult> vistaPublicada = new AtomicReference<>();

    public ScraperService(ScraperConfig config, ResultAggregator aggregator,
                          ScrapeRunPort scrapeRun, SitiosPort sitios, MlOutputPort mlOutput,
                          SiteRegistry siteRegistry, ProductPort productos,
                          IndexadorDeAtributos indexadorDeAtributos) {
        this(config, aggregator, scrapeRun, sitios, mlOutput, siteRegistry, productos,
             indexadorDeAtributos, evento -> { });
    }

    public ScraperService(ScraperConfig config, ResultAggregator aggregator,
                          ScrapeRunPort scrapeRun, SitiosPort sitios, MlOutputPort mlOutput,
                          SiteRegistry siteRegistry, ProductPort productos,
                          IndexadorDeAtributos indexadorDeAtributos, ApplicationEventPublisher eventos) {
        this(config, aggregator, scrapeRun, sitios, mlOutput, siteRegistry, productos,
             indexadorDeAtributos, eventos, StatusEvents.NONE);
    }

    @Autowired
    public ScraperService(ScraperConfig config, ResultAggregator aggregator,
                          ScrapeRunPort scrapeRun, SitiosPort sitios, MlOutputPort mlOutput,
                          SiteRegistry siteRegistry, ProductPort productos,
                          IndexadorDeAtributos indexadorDeAtributos, ApplicationEventPublisher eventos,
                          StatusEvents bus) {
        this.eventos      = eventos;
        this.bus          = bus;
        this.config       = config;
        this.aggregator   = aggregator;
        this.scrapeRun    = scrapeRun;
        this.sitios       = sitios;
        this.mlOutput     = mlOutput;
        this.siteRegistry = siteRegistry;
        this.productos    = productos;
        this.indexadorDeAtributos = indexadorDeAtributos;
    }

    @PostConstruct
    public void cargarDesdeBD() {
        try {
            for (var row : sitios.cargarSitiosDinamicos()) {
                sitiosExtras.add(new SitioExtra(
                        row.get("nombre"), row.get("url"), row.get("plataforma")));
            }
            LOG.info("[DB] {} sitios dinámicos cargados", sitiosExtras.size());
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando sitios: {}", e.getMessage());
        }

        try {
            var interrumpidos = scrapeRun.marcarInterrumpidosAlArrancar(java.time.Instant.now());
            if (!interrumpidos.isEmpty()) {
                LOG.warn("[DB] {} corrida(s) quedaron interrumpidas por un cierre anterior: {}",
                        interrumpidos.size(), interrumpidos);
            }
            interrumpida.set(scrapeRun.ultimaInterrumpida().orElse(null));
            var det = interrumpida.get();
            if (det != null) {
                LOG.warn("[DB] corrida {} quedó interrumpida: {} sitio(s) atendidos, "
                         + "{} pendiente(s). Se OFRECE retomarla; no se retoma sola.",
                        det.runId(), det.atendidos().size(), det.pendientes().size());
            }
        } catch (Exception e) {
            LOG.warn("[DB] No se pudo revisar corridas interrumpidas: {}", e.getMessage());
        }

        try {
            List<ar.scraper.model.Product> prods = productos.cargarProductos();
            if (!prods.isEmpty()) {
                synchronized (catalogLock) { lastResult = aggregator.fromDB(prods); }
                publicarCambio();
                com.fasterxml.jackson.databind.JsonNode mlOut = mlOutput.cargarMlOutput();
                if (mlOut != null) aggregator.setLastMlOutput(mlOut);
                transition(ScraperStatus.DONE, "Datos restaurados: " + prods.size() + " productos");
                LOG.info("[DB] Datos restaurados: {} productos", prods.size());
            }
        } catch (Exception e) {
            LOG.warn("[DB] Error restaurando resultados: {}", e.getMessage());
        }
    }

    public long snapshotVersion() { return snapshotVersion.get(); }

    private void publicarCambio() {
        AggregatedResult servido = getLastResult();
        if (vistaPublicada.getAndSet(servido) == servido) return;
        eventos.publishEvent(new CatalogoActualizado(snapshotVersion.incrementAndGet()));
    }

    public record SitioExtra(String nombre, String url, String plataforma) {}

    public enum SitioEstado { ESPERANDO, EN_CURSO, DONE, ERROR }

    public record SitioProgress(
        String nombre, SitioEstado estado, int productos, String error, long duracionMs) {}

    public record ProgressData(
        int total, int completados, int productosAcumulados,
        List<SitioProgress> sitios) {}

    public ScraperStatus    getStatus()       { return status.get(); }
    public String           getStatusMsg()    { return statusMsg.get(); }

    private void transition(ScraperStatus nuevo, String msg) {
        status.set(nuevo);
        statusMsg.set(msg);
        bus.publish(new StatusEvent.ScrapeStatus(nuevo, msg));
    }

    private void anunciar(String msg) {
        statusMsg.set(msg);
        bus.publish(new StatusEvent.ScrapeStatus(status.get(), msg));
    }

    synchronized void progreso(ProgressData p) {
        progressData = p;
        bus.publish(new StatusEvent.ScrapeProgress(p.total(), p.completados(), p.productosAcumulados(),
                p.sitios().stream()
                        .map(x -> new StatusEvent.SiteProgress(
                                x.nombre(), x.estado().name(), x.productos(), x.error(), x.duracionMs()))
                        .toList()));
    }
    @Override
    public AggregatedResult getLastResult() {
        AggregatedResult servido = servedResult;
        return servido != null ? servido : lastResult;
    }

    public java.util.Optional<java.time.Instant> cotaDeLectura() { return cotaDeLectura; }
    public int  getUltimasCategoriasRefinadas()         { return ultimasCategoriasRefinadas; }
    public void setUltimasCategoriasRefinadas(int n)    { ultimasCategoriasRefinadas = n; }
    public ProgressData     getProgressData() { return progressData; }
    public List<SitioExtra> getSitiosExtras() { return Collections.unmodifiableList(sitiosExtras); }
    public void clearLastResult() {
        synchronized (catalogLock) {
            this.lastResult = null;
            this.servedResult = null;
        }
        publicarCambio();
    }

    public void eliminarProductoDeMemoria(String url) {
        synchronized (catalogLock) {
            if (lastResult == null || url == null) return;
            List<Product> filtrados = lastResult.productos().stream()
                    .filter(p -> !url.equals(p.url()))
                    .toList();
            lastResult = new AggregatedResult(filtrados, lastResult.conteoPorSitio(),
                    lastResult.erroresPorSitio(), lastResult.facets(),
                    lastResult.minPrecio(), lastResult.maxPrecio(),
                    lastResult.statsPorSitio());
            servedResult = sinProducto(servedResult, url);
        }
        publicarCambio();
    }

    private static AggregatedResult sinProducto(AggregatedResult foto, String url) {
        if (foto == null) return null;
        List<Product> filtrados = foto.productos().stream()
                .filter(p -> !url.equals(p.url()))
                .toList();
        return new AggregatedResult(filtrados, foto.conteoPorSitio(), foto.erroresPorSitio(),
                foto.facets(), foto.minPrecio(), foto.maxPrecio(), foto.statsPorSitio());
    }

    public void actualizarProductoEnMemoria(String url, String categoria, String marca,
                                            String genero, String subCategoria, String rubro) {
        if (url == null) return;
        Product recargado = recargar(url);
        synchronized (catalogLock) {
            if (lastResult == null) return;
            lastResult = reclasificado(lastResult, url, recargado, categoria, marca, genero, subCategoria, rubro);
            servedResult = reclasificado(servedResult, url, recargado, categoria, marca, genero, subCategoria, rubro);
        }
        publicarCambio();
    }

    private Product recargar(String url) {
        try {
            List<Product> filas = productos.cargarProductosPorUrl(List.of(url));
            return filas == null || filas.isEmpty() ? null : filas.get(0);
        } catch (Exception e) {
            LOG.warn("[RECLASIFICAR] No se pudo recargar {}: {}", url, e.getMessage());
            return null;
        }
    }

    private static AggregatedResult reclasificado(AggregatedResult foto, String url, Product recargado,
                                                  String categoria, String marca, String genero,
                                                  String subCategoria, String rubro) {
        if (foto == null) return null;
        List<Product> parcheados = foto.productos().stream()
                .map(p -> url.equals(p.url())
                        ? recargado != null ? recargado : TIPOS.conTipo(p.toBuilder()
                                .categoria(noVacio(categoria, p.categoria()))
                                .genero(noVacio(genero, p.genero()))
                                .marca(noVacio(marca, p.marca()))
                                .rubro(noVacio(rubro, p.rubro()))
                                .subCategoria(noVacio(subCategoria, p.subCategoria()))
                                .build())
                        : p)
                .toList();
        return new AggregatedResult(parcheados, foto.conteoPorSitio(), foto.erroresPorSitio(),
                ResultAggregator.calcularFacets(parcheados), foto.minPrecio(), foto.maxPrecio(),
                foto.statsPorSitio());
    }

    private static String noVacio(String nuevo, String anterior) {
        return StringUtils.isNotBlank(nuevo) ? nuevo : anterior;
    }

    public void setLastResultParaTest(AggregatedResult result) {
        synchronized (catalogLock) { this.lastResult = result; }
        publicarCambio();
    }

    public void recomputarFinanciacion(ResultAggregator aggregator) {
        synchronized (catalogLock) {
            AggregatedResult actual = this.lastResult;
            if (actual == null) return;

            this.lastResult = refinanciado(actual, aggregator);
            this.servedResult = refinanciado(this.servedResult, aggregator);
        }
        publicarCambio();
    }

    private static AggregatedResult refinanciado(AggregatedResult foto, ResultAggregator aggregator) {
        if (foto == null) return null;
        List<Product> reenriquecidos = aggregator.financiacionEnricher().enriquecer(foto.productos());
        return new AggregatedResult(reenriquecidos, foto.conteoPorSitio(), foto.erroresPorSitio(),
                foto.facets(), foto.minPrecio(), foto.maxPrecio(), foto.statsPorSitio());
    }

    public void agregarSitio(String nombre, String url, String plataforma) {
        sitiosExtras.removeIf(s -> s.nombre().equalsIgnoreCase(nombre));
        sitiosExtras.add(new SitioExtra(nombre, url, plataforma));
    }
    public boolean eliminarSitio(String nombre) {
        return sitiosExtras.removeIf(s -> s.nombre().equalsIgnoreCase(nombre));
    }

    public boolean iniciarScraping(Set<String> sitiosSeleccionados, boolean forceRetrain) {
        if (!tomarElTurno()) return false;
        this.forceRetrain = forceRetrain;
        anunciar("Iniciando scrapers...");
        Thread.ofVirtual().start(() -> {
            try { ejecutarScraping(sitiosSeleccionados); }
            catch (Throwable t) { cerrarPorFallo(t, "Error: "); }
        });
        return true;
    }

    public boolean iniciarScraping(Set<String> sitiosSeleccionados) {
        return iniciarScraping(sitiosSeleccionados, false);
    }

    private boolean tomarElTurno() {
        return tomarElTurnoDesde() != null;
    }

    private ScraperStatus tomarElTurnoDesde() {
        for (ScraperStatus libre : new ScraperStatus[]{
                ScraperStatus.IDLE, ScraperStatus.DONE, ScraperStatus.ERROR}) {
            if (status.compareAndSet(libre, ScraperStatus.RUNNING)) return libre;
        }
        return null;
    }

    public Map<String, Integer> renormalizarCatalogo() {
        ScraperStatus previo = tomarElTurnoDesde();
        if (previo == null) {
            throw new ar.scraper.api.ApiException(org.springframework.http.HttpStatus.CONFLICT, "scrape_en_curso",
                    "Hay un scraping en curso. Esperá a que termine y volvé a intentar.");
        }
        String mensajePrevio = statusMsg.get();
        renormalizando = true;
        try {
            anunciar("Re-normalizando el catálogo...");
            AtomicReference<Map<String, Integer>> salida = new AtomicReference<>();
            boolean tomado = aggregator.getPythonRunner().conSlotDeScoring(
                    () -> salida.set(aggregator.renormalizarCatalogo()));
            if (!tomado) {
                throw new ar.scraper.api.ApiException(org.springframework.http.HttpStatus.CONFLICT, "ml_en_curso",
                        "Ya hay una corrida del pipeline ML en vuelo. Esperá a que termine y volvé a intentar.");
            }
            Map<String, Integer> resultado = salida.get();
            if (recargaPendiente || resultado == null || lastResult == null
                    || resultado.getOrDefault("escriturasAplicadas", 1) != 0
                    || resultado.getOrDefault("atributosEscritos", 0) != 0) {
                recargarCatalogoTrasRenormalizar();
            }
            if (resultado != null && resultado.getOrDefault("escriturasAplicadas", 0) > 0) {
                compactarProductos();
            }
            return resultado;
        } finally {
            renormalizando = false;
            cancelado.set(false);
            transition(previo, mensajePrevio);
        }
    }

    private void compactarProductos() {
        try {
            productos.compactarTrasEscrituraMasiva();
        } catch (RuntimeException e) {
            LOG.warn("[RENORM] Escrito en la DB pero VACUUM (ANALYZE) productos falló: {}", e.getMessage());
        }
    }

    public void recargarCatalogo() {
        ScraperStatus previo = tomarElTurnoDesde();
        if (previo == null) return;
        String mensajePrevio = statusMsg.get();
        try {
            recargarCatalogoTrasRenormalizar();
        } finally {
            transition(previo, mensajePrevio);
        }
    }

    private void recargarCatalogoTrasRenormalizar() {
        recargaPendiente = true;
        try {
            AggregatedResult nuevo = aggregator.fromDB(productos.cargarProductos());
            synchronized (catalogLock) { lastResult = nuevo; }
            recargaPendiente = false;
            publicarCambio();
        } catch (Exception e) {
            LOG.warn("[RENORM] Escrito en la DB pero no se pudo recargar el catálogo en memoria: {}", e.getMessage());
        }
    }

    private void ejecutarScraping(Set<String> sitiosSeleccionados) throws Exception {
        ejecutarScraping(sitiosSeleccionados, null);
    }

    private void ejecutarScraping(Set<String> sitiosSeleccionados, RunState adoptada) throws Exception {
        long runStart = System.currentTimeMillis();
        String ts = LocalDateTime.now().format(TS);

        List<ScraperConfig.SiteConfig> todos = ordenarPorHistorial(buildSiteList(sitiosSeleccionados));
        int totalSitios = todos.size();

        if (totalSitios == 0) {
            RUN_LOG.warn("[AVISO]   No hay ningún sitio que scrapear ({}). "
                         + "La corrida se cierra sin tocar el catálogo.",
                    sitiosSeleccionados == null ? "registro vacío"
                            : "ninguno de " + sitiosSeleccionados + " está en el registro");
            if (adoptada != null) adoptarCorrida(adoptada);
            cerrarRun("CANCELLED", lastResult != null ? lastResult.productos().size() : 0);
            transition(ScraperStatus.DONE, "No había sitios que scrapear");
            return;
        }

        cancelado.set(false);
        parada.rearmar();
        playwrightsVivos.clear();
        if (adoptada != null) {
            adoptarCorrida(adoptada);
            RUN_LOG.info("[RETOMA]  corrida {} retomada con {} sitio(s) pendientes",
                    adoptada.runId(), totalSitios);
        } else {
            abrirRun(todos);
        }

        List<SitioProgress> progSitios = Collections.synchronizedList(new ArrayList<>());
        for (var site : todos) {
            progSitios.add(new SitioProgress(site.nombre(), SitioEstado.ESPERANDO, 0, null, 0));
        }
        progreso(new ProgressData(totalSitios, 0, 0, progSitios));

        RUN_LOG.info("════════════════════════════════════════════════════════");
        RUN_LOG.info("[INICIO] {} | Sitios: {} | Precio: ${} - ${}",
                ts, totalSitios, fmt(config.getPrecioMinimo()), fmt(config.getPrecioMaximo()));
        RUN_LOG.info("────────────────────────────────────────────────────────");

        int threads = Math.min(config.getThreadsParalelos(), totalSitios);
        ExecutorService exec = Executors.newFixedThreadPool(threads);
        ExecutorCompletionService<ScrapeResult> ecs = new ExecutorCompletionService<>(exec);
        IndiceDeSitios indice = new IndiceDeSitios(
                todos.stream().map(ScraperConfig.SiteConfig::nombre).toList());
        AtomicInteger completados = new AtomicInteger(0);
        AtomicInteger productosAcumulados = new AtomicInteger(0);
        AtomicReference<UpsertStats> upsertPorSitio = new AtomicReference<>(UpsertStats.CERO);
        List<ScrapeResult> resultados;
        try {
            for (int i = 0; i < todos.size(); i++) {
                final int idx = i;
                final var site = todos.get(i);
                ecs.submit(() -> {
                    try {
                        return correrSitio(site, idx, progSitios, totalSitios, () -> scrapearConNavegador(site));
                    } catch (Exception e) {
                        return new ScrapeResult(site.nombre(), List.of(), e.getMessage(), 0);
                    }
                });
            }
            exec.shutdown();

            long timeoutGlobalMin = Math.max(1, config.getTimeoutGlobalMin());
            long deadline = System.currentTimeMillis() + timeoutGlobalMin * 60_000L;
            resultados = SiteResultCollector.recolectar(
                    ecs, totalSitios, deadline, TIMEOUT_POR_SITIO_S, POLL_GRANULARIDAD_MS, GRACIA_SITIO_MS,
                    cancelado,
                    r -> {
                        int n = r.productos().size();
                        cerrarSitio(r, progSitios, indice);

                        int comp = completados.incrementAndGet();
                        int prods = productosAcumulados.addAndGet(n);
                        progreso(new ProgressData(totalSitios, comp, prods, List.copyOf(progSitios)));
                        anunciar(comp + "/" + totalSitios + " sitios — " + prods + " productos (en curso)");
                        logSitioResult(r);

                        if (!r.productos().isEmpty()) {
                            try {
                                var normalizados = aggregator.normalizarParaUpsertParcial(r.productos());
                                upsertPorSitio.accumulateAndGet(productos.upsertParcial(r.sitio(), normalizados, r.arbolDeCategorias()),
                                        UpsertStats::sumar);
                                Set<String> urlsDelSitio = normalizados.stream()
                                        .map(Product::url)
                                        .filter(u -> StringUtils.isNotBlank(u))
                                        .collect(Collectors.toSet());
                                refrescarCatalogo(r.sitio(), urlsDelSitio);
                            } catch (Exception ex) {
                                LOG.warn("[PARCIAL] Error: {}", ex.getMessage());
                            }
                        }
                    });
            exec.shutdownNow();
        } catch (Throwable t) {
            parada.detener(t, exec, this::cerrarPlaywrightsHuerfanos);
            throw t;
        }

        if (!cancelado.get()) {
            for (SitioProgress sp : progSitios) {
                if (sp.estado() == SitioEstado.EN_CURSO || sp.estado() == SitioEstado.ESPERANDO) {
                    int idx = indice.de(sp.nombre());
                    if (idx >= 0) actualizarProgreso(progSitios, idx, SitioEstado.ERROR, 0, "Deadline", 0);
                    resultados.add(new ScrapeResult(sp.nombre(), List.of(), UltimaCorrida.ERROR_DEADLINE_GLOBAL, 0));
                    registrarSitioTerminado(sp.nombre(), "ERROR", 0, UltimaCorrida.ERROR_DEADLINE_GLOBAL);
                    RUN_LOG.warn("[SITIO]   {} →    0 productos  (deadline global)",
                            String.format("%-15s", sp.nombre()));
                }
            }
            progreso(new ProgressData(totalSitios, completados.get(), productosAcumulados.get(),
                    List.copyOf(progSitios)));
        }

        if (cancelado.get()) {
            cerrarPlaywrightsHuerfanos();
            cerrarRun("CANCELLED", 0);
            transition(ScraperStatus.DONE, "Cancelado — el catálogo quedó como estaba");
            RUN_LOG.warn("[CANCEL]  Corrida cancelada: no se agregó ni se hizo soft-delete.");
            RUN_LOG.info("════════════════════════════════════════════════════════");
            return;
        }

        anunciar("Procesando y agregando resultados...");
        RunState corrida = runState.get();
        ar.scraper.scrape.CorridaEnCurso enCurso = corrida != null
                ? new ar.scraper.scrape.CorridaEnCurso(corrida.runId(), corrida.startedAt())
                : null;

        List<RendimientoDeSitio> rendimientos = rendimientosDe(resultados);
        AggregatedResult delBatch = aggregator.agregar(resultados, forceRetrain, enCurso);
        resultados = null;
        synchronized (catalogLock) {
            lastResult = catalogoEntero(delBatch);
        }
        publicarCambio();

        try {
            indexadorDeAtributos.indexar(lastResult.productos());
        } catch (Exception e) {
            LOG.error("[ATRIBUTOS] No se pudieron guardar los atributos de los productos: {}", e.getMessage());
        }

        List<SiteYieldGuard.Alerta> alertas = alertasDe(rendimientos, corrida);
        if (!alertas.isEmpty()) {
            synchronized (catalogLock) {
                lastResult = new AggregatedResult(
                        lastResult.productos(), lastResult.conteoPorSitio(),
                        SiteYieldGuard.fusionarEnErrores(lastResult.erroresPorSitio(), alertas),
                        lastResult.facets(), lastResult.minPrecio(), lastResult.maxPrecio(),
                        lastResult.statsPorSitio());
            }
            publicarCambio();
            for (SiteYieldGuard.Alerta a : alertas) {
                LOG.warn("[SALUD] {}", a.mensaje());
                RUN_LOG.warn("[SALUD]   {}", a.mensaje());
            }
        }
        cerrarRun("COMPLETED", lastResult != null ? lastResult.productos().size() : 0);

        anunciar("Entrenando modelo ML en background...");
        ultimasCategoriasRefinadas = aggregator.getLastCatRefinadas();
        long durMs = System.currentTimeMillis() - runStart;

        long conFoto = lastResult.productos().stream()
                .filter(p -> StringUtils.isNotBlank(p.imagenUrl())).count();
        long sinFoto = lastResult.productos().size() - conFoto;

        RUN_LOG.info("────────────────────────────────────────────────────────");
        RUN_LOG.info("[FIN]     Productos: {} únicos  |  Con foto: {}  Sin foto: {}  |  Duración: {}",
                lastResult.productos().size(), conFoto, sinFoto, formatDuracion(durMs));
        UpsertStats upsert = upsertPorSitio.get();
        RUN_LOG.info("[DB]      Por sitio: {} nuevos / {} precio cambió / {} sin cambio",
                upsert.nuevos(), upsert.actualizados(), upsert.sinCambios());

        List<String> vacios = rendimientos.stream()
                .filter(r -> r.productos() == 0 && StringUtils.isBlank(r.error()))
                .map(RendimientoDeSitio::sitio).toList();
        if (!vacios.isEmpty())
            RUN_LOG.info("[AVISO]   Sitios sin productos: {}", String.join(", ", vacios));

        List<String> conError = rendimientos.stream()
                .filter(r -> StringUtils.isNotBlank(r.error()))
                .map(r -> r.sitio() + " (" + truncar(r.error(), 50) + ")").toList();
        if (!conError.isEmpty())
            RUN_LOG.info("[ERRORES] {}", String.join(" | ", conError));

        RUN_LOG.info("════════════════════════════════════════════════════════");

        transition(ScraperStatus.DONE, "Completado: " + lastResult.productos().size() + " productos");
    }

    List<SiteYieldGuard.Alerta> alertasDeRendimiento(List<ScrapeResult> resultados, RunState corrida) {
        return alertasDe(rendimientosDe(resultados), corrida);
    }

    private record RendimientoDeSitio(String sitio, int productos, String error) {}

    private static List<RendimientoDeSitio> rendimientosDe(List<ScrapeResult> resultados) {
        return resultados.stream()
                .map(r -> new RendimientoDeSitio(r.sitio(), r.productos().size(), r.error()))
                .toList();
    }

    private List<SiteYieldGuard.Alerta> alertasDe(List<RendimientoDeSitio> resultados, RunState corrida) {
        Map<String, Integer> baselinePorClave;
        try {
            baselinePorClave = scrapeRun.ultimoRendimientoPositivo(corrida != null ? corrida.runId() : -1L);
        } catch (Exception e) {
            LOG.warn("[SALUD] no se pudo leer el historial de rendimiento, se omite la guardia: {}",
                    e.getMessage());
            return List.of();
        }
        Map<String, Integer> previo = new HashMap<>();
        Map<String, Integer> actual = new HashMap<>();
        for (RendimientoDeSitio r : resultados) {
            previo.put(r.sitio(), baselinePorClave.getOrDefault(
                    SiteClassification.sitioKey(r.sitio()), 0));
            actual.put(r.sitio(), r.productos());
        }
        Map<String, String> errores = new HashMap<>();
        for (RendimientoDeSitio r : resultados) {
            if (StringUtils.isNotBlank(r.error())) errores.put(r.sitio(), r.error());
        }
        return SiteYieldGuard.evaluar(previo, actual, actual.keySet(), errores);
    }

    ScrapeResult scrapearConNavegador(ScraperConfig.SiteConfig site) {
        Playwright pw = Playwright.create();
        playwrightsVivos.add(pw);
        try {
            if (cancelado.get() || parada.detenida()) throw new RunCancelled();
            BaseScraper scraper = ScraperFactory.crear(config, site, siteRegistry, bus::publish);
            return scraper.ejecutar(pw);
        } finally {
            playwrightsVivos.remove(pw);
            pw.close();
        }
    }

    private void refrescarCatalogo(String sitio, Set<String> urlsDelSitio) {
        if (lastResult != null && fusionarSitio(sitio, urlsDelSitio)) {
            publicarCambio();
            return;
        }
        var todosActuales = productos.cargarProductos();
        if (todosActuales.isEmpty()) return;
        synchronized (catalogLock) {
            lastResult = aggregator.fromDBParcial(todosActuales, lastResult, urlsDelSitio);
        }
        publicarCambio();
        LOG.debug("[PARCIAL] {} → {} productos totales", sitio, todosActuales.size());
    }

    private boolean fusionarSitio(String sitio, Set<String> urlsDelSitio) {
        List<Product> frescos = productos.cargarProductosPorUrl(urlsDelSitio);
        synchronized (catalogLock) {
            AggregatedResult previo = lastResult;
            if (previo == null) return false;
            lastResult = aggregator.fusionarRefrescados(previo, urlsDelSitio, frescos);
            LOG.debug("[PARCIAL] {} → {} productos totales", sitio, lastResult.productos().size());
            return true;
        }
    }

    AggregatedResult catalogoEntero(AggregatedResult delBatch) {
        try {
            List<Product> activos = productos.cargarProductos();
            if (activos.isEmpty()) return conTipos(delBatch);

            Set<String> urlsDelBatch = delBatch.productos().stream()
                    .map(Product::url)
                    .filter(u -> StringUtils.isNotBlank(u))
                    .collect(Collectors.toSet());

            AggregatedResult completo = aggregator.fromDBParcial(activos, lastResult, urlsDelBatch);
            return new AggregatedResult(
                    completo.productos(), completo.conteoPorSitio(),
                    delBatch.erroresPorSitio(), completo.facets(),
                    completo.minPrecio(), completo.maxPrecio(), delBatch.statsPorSitio());
        } catch (Exception e) {
            LOG.warn("[AGG] no se pudo recargar el catálogo completo tras agregar, "
                     + "queda sólo lo de esta corrida: {}", e.getMessage());
            return conTipos(delBatch);
        }
    }

    private static AggregatedResult conTipos(AggregatedResult resultado) {
        List<Product> conTipo = resultado.productos().stream().map(TIPOS::conTipo).toList();
        return new AggregatedResult(conTipo, resultado.conteoPorSitio(), resultado.erroresPorSitio(),
                resultado.facets(), resultado.minPrecio(), resultado.maxPrecio(), resultado.statsPorSitio());
    }

    List<ScraperConfig.SiteConfig> ordenarPorHistorial(List<ScraperConfig.SiteConfig> sitios) {
        try {
            List<ScraperConfig.SiteConfig> orden =
                    OrdenDeSitios.masLargosPrimero(sitios, scrapeRun.duracionesHistoricasMs());
            RUN_LOG.info("[ORDEN]   {}", orden.stream().map(ScraperConfig.SiteConfig::nombre)
                    .collect(Collectors.joining(", ")));
            return orden;
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudo leer el historial de duraciones, orden de config: {}",
                    e.getMessage());
            return sitios;
        }
    }

    ScrapeResult correrSitio(ScraperConfig.SiteConfig site, int idx, List<SitioProgress> progSitios,
                             int totalSitios, java.util.concurrent.Callable<ScrapeResult> intento)
            throws InterruptedException {
        actualizarProgreso(progSitios, idx, SitioEstado.EN_CURSO, 0, null, 0);
        registrarSitioEnCurso(site.nombre());
        synchronized (this) {
            ProgressData actual = progressData;
            progreso(new ProgressData(totalSitios,
                    actual == null ? 0 : actual.completados(),
                    actual == null ? 0 : actual.productosAcumulados(),
                    List.copyOf(progSitios)));
        }
        RUN_LOG.info("[INICIO]  {} scrapeando...", String.format("%-15s", site.nombre()));
        return withRetry(intento, 3, 2000, () -> cancelado.get() || parada.detenida());
    }

    private void actualizarProgreso(List<SitioProgress> lista, int idx,
                                    SitioEstado estado, int n, String error, long ms) {
        if (idx < 0 || idx >= lista.size()) return;
        SitioProgress old = lista.get(idx);
        lista.set(idx, new SitioProgress(old.nombre(), estado, n, error, ms));
    }

    private final java.util.concurrent.atomic.AtomicReference<
            ar.scraper.scrape.CorridaInterrumpida> interrumpida =
            new java.util.concurrent.atomic.AtomicReference<>();

    public ar.scraper.scrape.CorridaInterrumpida getInterrumpida() {
        return interrumpida.get();
    }

    public java.util.Optional<UltimaCorrida> getUltimaCorridaCompletada() {
        List<String> registro = buildSiteList(null).stream().map(ScraperConfig.SiteConfig::nombre).toList();
        return scrapeRun.ultimaCompletada().map(u -> u.conNombresDelRegistro(registro));
    }

    public boolean reanudar() {
        var det = interrumpida.get();
        if (det == null) return false;
        if (!tomarElTurno()) return false;

        try {
            List<String> nombresActuales = buildSiteList(null).stream()
                    .map(ScraperConfig.SiteConfig::nombre).toList();
            scrapeRun.marcarAusentesDelRegistro(det.runId(), nombresActuales);

            var actualizada = scrapeRun.ultimaInterrumpida().orElse(det);
            scrapeRun.reabrir(det.runId());
            interrumpida.set(null);

            RunState adoptada = new RunState(det.runId(), det.uuid(), det.startedAt());
            cancelado.set(false);
            playwrightsVivos.clear();

            if (actualizada.pendientes().isEmpty()) {
                anunciar("Retomando: sólo la pasada final");
                Thread.ofVirtual().start(() -> soloPasadaFinal(adoptada));
            } else {
                anunciar("Retomando " + actualizada.pendientes().size() + " sitio(s)...");
                Set<String> pendientes = new HashSet<>(actualizada.pendientes());
                Thread.ofVirtual().start(() -> {
                    try { ejecutarScraping(pendientes, adoptada); }
                    catch (Throwable t) { cerrarPorFallo(t, "Error al retomar: "); }
                });
            }
            return true;
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudo retomar la corrida {}: {}", det.runId(), e.getMessage());
            transition(ScraperStatus.ERROR, "No se pudo retomar: " + e.getMessage());
            return false;
        }
    }

    public int descartarInterrumpidas() {
        try {
            List<Long> cerradas = scrapeRun.descartarInterrumpidas(java.time.Instant.now());
            interrumpida.set(null);
            if (!cerradas.isEmpty())
                RUN_LOG.warn("[DESCARTE] {} corrida(s) interrumpida(s) cerradas sin retomar: {}",
                        cerradas.size(), cerradas);
            return cerradas.size();
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudieron descartar las corridas interrumpidas: {}", e.getMessage());
            return 0;
        }
    }

    private void soloPasadaFinal(RunState corrida) {
        try {
            adoptarCorrida(corrida);
            anunciar("Barrido final de la corrida retomada...");
            productos.upsertProductos(List.of(),
                    new ar.scraper.scrape.CorridaEnCurso(corrida.runId(), corrida.startedAt()));

            List<ar.scraper.model.Product> prods = productos.cargarProductos();
            synchronized (catalogLock) { lastResult = aggregator.fromDB(prods); }
            publicarCambio();

            cerrarRun("COMPLETED", prods.size());
            transition(ScraperStatus.DONE, "Corrida retomada y cerrada: " + prods.size() + " productos");
            RUN_LOG.info("[RETOMA]  pasada final completada, {} productos", prods.size());
        } catch (Throwable t) {
            cerrarPorFallo(t, "Error en la pasada final: ");
        }
    }

    private void cerrarPorFallo(Throwable t, String prefijo) {
        String detalle = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
        parada.detener(t, null, this::cerrarPlaywrightsHuerfanos);
        try {
            RUN_LOG.error("[ERROR FATAL] {}", detalle, t);
            cerrarRun("ERROR", 0);
        } catch (Throwable segundo) {
            LOG.warn("[RUN] el cierre de la corrida falló: {}", segundo.toString());
        } finally {
            transition(ScraperStatus.ERROR, prefijo + detalle);
        }
        if (t instanceof VirtualMachineError vme) throw vme;
    }

    public boolean cancelar() {
        if (status.get() != ScraperStatus.RUNNING || renormalizando) return false;
        cancelado.set(true);
        anunciar("Cancelando...");
        RUN_LOG.warn("[CANCEL]  Cancelación pedida por el usuario");
        return true;
    }

    public boolean estaCancelado() { return cancelado.get(); }

    private void cerrarPlaywrightsHuerfanos() {
        int sobrevivientes = playwrightsVivos.size();
        if (sobrevivientes == 0) {
            LOG.info("[CANCEL] no quedaron instancias de Playwright vivas");
            return;
        }
        LOG.warn("[CANCEL] cerrando {} instancia(s) de Playwright que sobrevivieron "
                 + "a shutdownNow()", sobrevivientes);
        for (Playwright pw : playwrightsVivos) {
            try {
                pw.close();
            } catch (Exception e) {
                LOG.warn("[CANCEL] no se pudo cerrar una instancia: {}", e.getMessage());
            }
        }
        playwrightsVivos.clear();
    }

    void abrirRun(List<ScraperConfig.SiteConfig> sitios) {
        try {
            java.util.UUID uuid = java.util.UUID.randomUUID();
            java.time.Instant arranque = java.time.Instant.now();
            List<String> nombres = sitios.stream().map(ScraperConfig.SiteConfig::nombre).toList();
            long runId = scrapeRun.crear(uuid, arranque, null, null, nombres);
            java.time.Instant persistido = scrapeRun.startedAtDe(runId).orElse(arranque);
            adoptarCorrida(new RunState(runId, uuid, persistido));
            LOG.info("[RUN] corrida {} abierta con {} sitios", runId, nombres.size());
        } catch (Exception e) {
            runState.set(null);
            liberarLectores();
            LOG.warn("[RUN] no se pudo abrir la corrida, sigue sin registro: {}", e.getMessage());
        }
    }

    private void adoptarCorrida(RunState corrida) {
        runState.set(corrida);
        aislarLectores(corrida.startedAt());
    }

    private void aislarLectores(java.time.Instant arranque) {
        boolean hayCorridaCompletada;
        try {
            hayCorridaCompletada = scrapeRun.existeCorridaCompletada();
        } catch (Exception e) {
            hayCorridaCompletada = false;
            LOG.warn("[RUN] no se pudo resolver la cota de lectura, se sirve todo: {}",
                    e.getMessage());
        }
        synchronized (catalogLock) {
            servedResult = lastResult;
            cotaDeLectura = hayCorridaCompletada
                    ? java.util.Optional.of(arranque)
                    : java.util.Optional.empty();
        }
        publicarCambio();
    }

    private void liberarLectores() {
        synchronized (catalogLock) {
            servedResult = null;
            cotaDeLectura = java.util.Optional.empty();
        }
        publicarCambio();
    }

    private void registrarSitioEnCurso(String sitio) {
        RunState estado = runState.get();
        if (estado == null) return;
        try {
            scrapeRun.marcarSitioEnCurso(estado.runId(), sitio, java.time.Instant.now());
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudo marcar '{}' en curso: {}", sitio, e.getMessage());
        }
    }

    static SitioEstado estadoDe(ScrapeResult r) {
        return StringUtils.isNotBlank(r.error()) && r.productos().isEmpty() ? SitioEstado.ERROR : SitioEstado.DONE;
    }

    void cerrarSitio(ScrapeResult r, List<SitioProgress> progSitios, IndiceDeSitios indice) {
        SitioEstado estado = estadoDe(r);
        int idx = indice.de(r.sitio());
        if (idx >= 0) actualizarProgreso(progSitios, idx, estado, r.productos().size(), r.error(), r.duracionMs());
        registrarSitioTerminado(r.sitio(), estado == SitioEstado.ERROR ? "ERROR" : "DONE",
                r.productos().size(), r.error());
    }

    private void registrarSitioTerminado(String sitio, String status, int productos, String error) {
        RunState estado = runState.get();
        if (estado == null) return;
        try {
            scrapeRun.marcarSitioTerminado(estado.runId(), sitio, status, productos, error,
                    java.time.Instant.now());
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudo cerrar '{}': {}", sitio, e.getMessage());
        }
    }

    void cerrarRun(String status, int productos) {
        RunState estado = runState.getAndSet(null);
        liberarLectores();
        if (estado == null) return;
        try {
            scrapeRun.finalizar(estado.runId(), status, productos, java.time.Instant.now());
            LOG.info("[RUN] corrida {} cerrada como {} con {} productos",
                    estado.runId(), status, productos);
        } catch (Exception e) {
            LOG.warn("[RUN] no se pudo cerrar la corrida {}: {}", estado.runId(), e.getMessage());
        }
    }

    private List<ScraperConfig.SiteConfig> buildSiteList(Set<String> seleccionados) {
        List<ScraperConfig.SiteConfig> todos = new ArrayList<>(config.getSitiosActivos());
        for (SitioExtra extra : sitiosExtras)
            todos.add(new ScraperConfig.SiteConfig(extra.nombre(), extra.url(), "indumentaria"));
        if (seleccionados != null && !seleccionados.isEmpty()) {
            todos = todos.stream()
                    .filter(s -> seleccionados.stream()
                            .anyMatch(sel -> sel.equalsIgnoreCase(s.nombre())))
                    .collect(Collectors.toList());
        }
        return todos;
    }

    private void logSitioResult(ScrapeResult r) {
        int n = r.productos().size();
        long ms = r.duracionMs();
        boolean err = StringUtils.isNotBlank(r.error());
        long conFoto = r.productos().stream()
                .filter(p -> StringUtils.isNotBlank(p.imagenUrl())).count();
        String nombre = String.format("%-15s", r.sitio());
        String dur    = String.format("%.1fs", ms / 1000.0);
        if (err && n == 0)
            RUN_LOG.error("[SITIO]   {} →    0 productos  ({})  ERROR: {}", nombre, dur, truncar(r.error(), 80));
        else if (n == 0)
            RUN_LOG.warn("[SITIO]   {} →    0 productos  ({})  sin resultados", nombre, dur);
        else
            RUN_LOG.info("[SITIO]   {} → {} productos  ({})  fotos: {}/{}",
                    nombre, String.format("%4d", n), dur, conFoto, n);
    }

    private static String fmt(double v)       { return String.format("%,.0f", v); }
    private static String formatDuracion(long ms) {
        long s = ms / 1000; return s < 60 ? s + "s" : (s/60) + "m " + (s%60) + "s";
    }
    private static String truncar(String s, int max) {
        if (s == null) return ""; return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    static Future<ScrapeResult> esperarResultado(
            ExecutorCompletionService<ScrapeResult> ecs, long deadlineMs,
            long granularidadMs, java.util.concurrent.atomic.AtomicBoolean cancelado)
            throws InterruptedException {
        while (true) {
            if (cancelado.get()) return null;

            long restanteMs = deadlineMs - System.currentTimeMillis();
            if (restanteMs <= 0) return null;

            Future<ScrapeResult> f =
                    ecs.poll(Math.min(granularidadMs, restanteMs), TimeUnit.MILLISECONDS);
            if (f != null) return f;
        }
    }

    static ScrapeResult withRetry(java.util.concurrent.Callable<ScrapeResult> task,
                                  int maxAttempts, long baseDelayMs)
            throws InterruptedException {
        return withRetry(task, maxAttempts, baseDelayMs, () -> false);
    }

    static ScrapeResult withRetry(java.util.concurrent.Callable<ScrapeResult> task,
                                  int maxAttempts, long baseDelayMs,
                                  java.util.function.BooleanSupplier cancelado)
            throws InterruptedException {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .intervalFunction(attempt -> baseDelayMs * attempt)
                .retryOnException(e -> !(e instanceof InterruptedException)
                        && !(e instanceof RunCancelled) && !cancelado.getAsBoolean())
                .build();
        Retry retry = Retry.of("site-scrape", config);
        retry.getEventPublisher().onRetry(ev -> {
            if (ev.getLastThrowable() instanceof BrowserCrashedException c) {
                LOG.warn("[{}] el navegador se cayó (intento {}/{}): reintentando con uno nuevo",
                        c.sitio(), ev.getNumberOfRetryAttempts(), maxAttempts);
            }
        });
        try {
            return retry.executeCallable(() -> {
                if (cancelado.getAsBoolean()) throw new RunCancelled();
                return task.call();
            });
        } catch (RunCancelled c) {
            return new ScrapeResult("", List.of(), "cancelado", 0);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw ie;
        } catch (Exception e) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt();
                throw new InterruptedException();
            }
            String sitio = e instanceof BrowserCrashedException c ? c.sitio() : "";
            return new ScrapeResult(sitio, List.of(), e.getMessage(), 0);
        }
    }

    private static final class RunCancelled extends RuntimeException {
        RunCancelled() {
            super(null, null, false, false);
        }
    }

    public String generarCsv() throws Exception {
        if (lastResult == null) return "";
        StringWriter sw = new StringWriter();
        try (CSVWriter w = new CSVWriter(sw)) {
            w.writeNext(new String[]{
                "Sitio","Nombre","Precio","Precio Original",
                "Categoria","Genero","Talles","URL","Imagen"});
            for (Product p : lastResult.productos()) {
                String tallesStr = p.talles() != null ? String.join("|", p.talles()) : "";
                w.writeNext(new String[]{
                    p.sitio(), p.nombre(), String.valueOf((long) p.precio()),
                    p.precioOriginal() != null ? String.valueOf(p.precioOriginal()) : "",
                    p.categoria()  != null ? p.categoria()  : "",
                    p.genero()     != null ? p.genero()     : "",
                    tallesStr,
                    p.url()        != null ? p.url()        : "",
                    p.imagenUrl()  != null ? p.imagenUrl()  : ""
                });
            }
        }
        return sw.toString();
    }
}

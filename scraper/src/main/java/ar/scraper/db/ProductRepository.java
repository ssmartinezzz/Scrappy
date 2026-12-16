package ar.scraper.db;

import ar.scraper.classification.RubroResolver;
import ar.scraper.classification.SiteClassification;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.catalog.ClasificacionBloqueada;
import ar.scraper.catalog.FavoritosProtegidosException;
import ar.scraper.catalog.Normalizacion;
import ar.scraper.catalog.ProductPort;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.catalog.SitioCategoriaPort;
import ar.scraper.model.SitioCategoriaNodo;
import ar.scraper.catalog.UpsertStats;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.promos.FilasDePromo;
import ar.scraper.segmento.SegmentoResolver;
import ar.scraper.tipoproducto.RegistroDeResolutoresDeTipo;
import ar.scraper.tipoproducto.TipoProducto;
import ar.scraper.model.promo.PromoFinanciacion;
import ar.scraper.model.promo.PromosDeCorrida;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.apache.commons.lang3.StringUtils;

@Repository
class ProductRepository implements ProductPort {

    private static final Logger LOG = LoggerFactory.getLogger(ProductRepository.class);
    private static final SegmentoResolver SEGMENTOS = SegmentoResolver.porDefecto();
    private static final RegistroDeResolutoresDeTipo TIPOS = RegistroDeResolutoresDeTipo.porDefecto();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_HIST_DAYS = 90;
    static final int FILAS_POR_LOTE = 2000;
    static final int FETCH_SIZE = 2000;
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final JdbcTemplate jdbc;
    private final RubroResolver rubroResolver;
    private final SiteRegistry siteRegistry;
    private final TransactionTemplate tx;
    private final JdbcTemplate streaming;
    private final TransactionTemplate lectura;
    private final SitioCategoriaPort sitioCategorias;
    private final int filasPorLote;

    @Autowired
    ProductRepository(DataSource dataSource, SiteRegistry siteRegistry, RubroResolver rubroResolver,
                      PlatformTransactionManager txManager, SitioCategoriaPort sitioCategorias) {
        this(dataSource, siteRegistry, rubroResolver, txManager, sitioCategorias, FILAS_POR_LOTE);
    }

    ProductRepository(DataSource dataSource, SiteRegistry siteRegistry, RubroResolver rubroResolver,
                      PlatformTransactionManager txManager, SitioCategoriaPort sitioCategorias,
                      int filasPorLote) {
        this.filasPorLote = filasPorLote;
        this.sitioCategorias = sitioCategorias;
        this.tx = new TransactionTemplate(txManager);
        this.jdbc = new JdbcTemplate(dataSource);
        this.streaming = new JdbcTemplate(dataSource);
        this.streaming.setFetchSize(FETCH_SIZE);
        this.lectura = new TransactionTemplate(txManager);
        this.lectura.setReadOnly(true);
        this.lectura.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.rubroResolver = rubroResolver;
        this.siteRegistry = siteRegistry;
    }

    @Override
    public UpsertStats upsertProductos(List<Product> productos) {
        return upsertProductos(productos, (ar.scraper.scrape.CorridaEnCurso) null);
    }

    @Override
    public UpsertStats upsertProductos(List<Product> productos,
                                       ar.scraper.scrape.CorridaEnCurso corrida) {
        return upsertProductos(productos, corrida, Set.of());
    }

    @Override
    public UpsertStats upsertProductos(List<Product> productos,
                                       ar.scraper.scrape.CorridaEnCurso corrida,
                                       Set<String> sitiosParciales) {
        return upsertProductos(productos, corrida, sitiosParciales, PromosDeCorrida.VACIO);
    }

    @Override
    public UpsertStats upsertProductos(List<Product> productos,
                                       ar.scraper.scrape.CorridaEnCurso corrida,
                                       Set<String> sitiosParciales, PromosDeCorrida promos) {
        return upsertProductos(productos, corrida, sitiosParciales, promos, null);
    }

    @Override
    public UpsertStats upsertProductos(List<Product> productos,
                                       ar.scraper.scrape.CorridaEnCurso corrida,
                                       Set<String> sitiosParciales, PromosDeCorrida promos,
                                       Map<String, SegmentoStats> segmentosStats) {
        try {
            return tx.execute(status -> upsertEnTransaccion(productos, corrida, sitiosParciales, promos,
                    segmentosStats, status));
        } catch (RuntimeException e) {
            LOG.warn("[DB] Upsert sin transacción: {}", e.getMessage());
            return new UpsertStats(0, 0, 0, 0);
        }
    }

    private UpsertStats upsertEnTransaccion(List<Product> productos,
                                            ar.scraper.scrape.CorridaEnCurso corrida,
                                            Set<String> sitiosParciales,
                                            PromosDeCorrida promos,
                                            Map<String, SegmentoStats> segmentosStats,
                                            TransactionStatus status) {
        String now   = LocalDateTime.now().format(DT);
        String today = LocalDate.now().format(DATE);

        try {
            SegmentoPrecioStatsWriter.guardar(jdbc, segmentosStats);
            UpsertStats upsert = upsertEnLotes(productos, now, today, true);
            upsertPromos(productos, promos);

            Alcance alcance = corrida != null
                    ? alcanceDelRun(corrida)
                    : alcanceDelBatch(productos);
            alcance.sitios().removeAll(sitiosParciales);
            int desactivados = softDeleteAusentes(alcance.urls(), now, alcance.sitios());

            purgarHistorialViejo();
            SegmentoPrecioStatsWriter.podar(jdbc, segmentosStats);

            LOG.info("[DB] Upsert: {} nuevos / {} precio cambió / {} sin cambio / {} desactivados",
                    upsert.nuevos(), upsert.actualizados(), upsert.sinCambios(), desactivados);
            return new UpsertStats(upsert.nuevos(), upsert.actualizados(), upsert.sinCambios(), desactivados);
        } catch (Exception e) {
            LOG.error("[DB] Error en upsert: {}", e.getMessage(), e);
            status.setRollbackOnly();
            return new UpsertStats(0, 0, 0, 0);
        }
    }

    private UpsertStats upsertEnLotes(List<Product> productos, String now, String fecha, boolean includeVisual)
            throws Exception {
        StringWriter buffer = new StringWriter();
        UpsertStats total = UpsertStats.CERO;
        JsonGenerator g = null;
        int enLote = 0;
        boolean conCategoria = false;
        for (Product p : productos) {
            if (StringUtils.isBlank(p.url())) continue;
            if (g == null) {
                buffer.getBuffer().setLength(0);
                g = MAPPER.getFactory().createGenerator(buffer);
                g.writeStartArray();
                enLote = 0;
                conCategoria = false;
            }
            escribirFila(g, p, now, fecha, includeVisual);
            conCategoria |= p.sitioCategoriaOrigenId() != null;
            if (++enLote == filasPorLote) {
                total = sumar(total, enviarLote(g, buffer, includeVisual, conCategoria));
                g = null;
            }
        }
        if (g != null) total = sumar(total, enviarLote(g, buffer, includeVisual, conCategoria));
        return total;
    }

    private void upsertPromos(List<Product> productos, PromosDeCorrida promos) throws IOException {
        List<FilasDePromo.Fila> filas = FilasDePromo.agrupar(productos, promos);
        if (filas.isEmpty() && promos.sitiosLeidos().isEmpty()) return;
        StringWriter out = new StringWriter();
        try (JsonGenerator g = MAPPER.getFactory().createGenerator(out)) {
            g.writeStartArray();
            for (FilasDePromo.Fila f : filas) escribirPromo(g, f);
            g.writeEndArray();
        }
        jdbc.query("SELECT sp_upsert_promos(?::jsonb, ?)", ps -> {
            ps.setString(1, out.toString());
            ps.setArray(2, ps.getConnection().createArrayOf("text", promos.sitiosLeidos().toArray()));
        }, rs -> {
        });
    }

    private static void escribirPromo(JsonGenerator g, FilasDePromo.Fila f) throws IOException {
        PromoFinanciacion p = f.promo();
        g.writeStartObject();
        g.writeStringField("sitio", f.sitio());
        g.writeStringField("medioPago", p.medioPago());
        g.writeStringField("tipoMedio", p.tipoMedio().sql());
        if (p.redMedioPago() != null) g.writeStringField("red", p.redMedioPago());
        g.writeStringField("tipo", p.tipo().sql());
        if (p.cuotas() != null) g.writeNumberField("cuotas", p.cuotas());
        else g.writeNullField("cuotas");
        if (p.pct() != null) g.writeNumberField("pct", p.pct());
        else g.writeNullField("pct");
        g.writeStringField("alcance", p.alcance().sql());
        g.writeStringField("vigenciaDesde", p.vigenciaDesde() != null ? p.vigenciaDesde().toString() : null);
        g.writeStringField("vigenciaHasta", p.vigenciaHasta() != null ? p.vigenciaHasta().toString() : null);
        g.writeStringField("textoFuente", p.textoFuente());
        g.writeArrayFieldStart("urls");
        for (String url : f.urls()) g.writeString(url);
        g.writeEndArray();
        g.writeEndObject();
    }

    private UpsertStats enviarLote(JsonGenerator g, StringWriter buffer, boolean includeVisual,
                                   boolean conCategoria) throws Exception {
        g.writeEndArray();
        g.close();
        return upsertRun(buffer.toString(), includeVisual, conCategoria);
    }

    private static UpsertStats sumar(UpsertStats a, UpsertStats b) {
        return new UpsertStats(a.nuevos() + b.nuevos(), a.actualizados() + b.actualizados(),
                a.sinCambios() + b.sinCambios(), 0);
    }

    private static void escribirTipo(JsonGenerator g, Product p) throws IOException {
        Optional<TipoProducto> tipo = TIPOS.resolver(p);
        if (tipo.isEmpty()) {
            g.writeNullField("tipoProducto");
            return;
        }
        g.writeObjectFieldStart("tipoProducto");
        g.writeStringField("categoria", tipo.get().categoria());
        g.writeStringField("marca", StringUtils.defaultString(tipo.get().marca()));
        g.writeStringField("modelo", StringUtils.defaultString(tipo.get().modelo()));
        g.writeStringField("clave", tipo.get().clave());
        g.writeStringField("etiqueta", tipo.get().etiqueta());
        g.writeEndObject();
    }

    private static void escribirFila(JsonGenerator g, Product p, String now, String fecha, boolean includeVisual)
            throws IOException {
        g.writeStartObject();
        g.writeStringField("url", p.url());
        g.writeStringField("sitio", p.sitio());
        g.writeStringField("nombre", p.nombre());
        g.writeNumberField("precio", p.precio());
        if (p.precioOriginal() != null) g.writeNumberField("precioOrig", p.precioOriginal());
        else g.writeNullField("precioOrig");
        g.writeStringField("imagenUrl", p.imagenUrl());
        g.writeStringField("categoria", p.categoria());
        g.writeStringField("genero", p.genero());
        g.writeArrayFieldStart("talles");
        if (p.talles() != null) for (String t : p.talles()) g.writeString(t);
        g.writeEndArray();
        MlColumnas ml = MlColumnas.de(p);
        g.writeArrayFieldStart("mlBadges");
        for (String b : ml.badges()) g.writeString(b);
        g.writeEndArray();
        g.writeNumberField("mlScore", ml.score());
        g.writeBooleanField("mlOferta", ml.oferta());
        g.writeStringField("mlTendencia", ml.tendencia());
        g.writeStringField("mlSegment", ml.segment());
        g.writeNumberField("mlZscore", ml.zscore());
        g.writeStringField("mlSegmento", ml.segmento());
        g.writeStringField("rubro", p.rubro() != null ? p.rubro() : "indumentaria");
        g.writeStringField("marca", p.marca() != null ? p.marca() : "");
        g.writeBooleanField("gymrat", p.gymrat());
        g.writeBooleanField("marcaPremium", p.marcaPremium());
        g.writeNumberField("cantidadUnidades", p.cantidadUnidades());
        g.writeStringField("subCategoria", p.subCategoria() != null ? p.subCategoria() : "");
        g.writeStringField("deporte", p.deporte() != null ? p.deporte() : "");
        g.writeStringField("segmentoCapacidad", SEGMENTOS.resolver(p).map(SegmentoResolver.Hoja::capacidad).orElse(""));
        escribirTipo(g, p);
        if (p.sitioCategoriaOrigenId() != null) g.writeNumberField("sitioCategoriaOrigenId", p.sitioCategoriaOrigenId());
        if (p.enStock() != null) g.writeBooleanField("enStock", p.enStock());
        else g.writeNullField("enStock");

        if (includeVisual) {
            Product.VisualAttrs visual = p.visual() != null ? p.visual() : Product.VisualAttrs.EMPTY;
            g.writeStringField("fit", visual.fit() != null ? visual.fit() : "");
            g.writeStringField("estampado", visual.estampado() != null ? visual.estampado() : "");
            g.writeStringField("escote", visual.escote() != null ? visual.escote() : "");
            g.writeStringField("colorDominante", visual.colorDominante() != null ? visual.colorDominante() : "");
        }

        g.writeStringField("now", now);
        g.writeStringField("fecha", fecha);
        g.writeEndObject();
    }

    private record Alcance(Set<String> urls, Set<String> sitios) {}

    private Alcance alcanceDelRun(ar.scraper.scrape.CorridaEnCurso corrida) {
        Set<String> urls   = new LinkedHashSet<>();
        Set<String> sitios = new LinkedHashSet<>();
        String sql = "SELECT p.url, p.sitio"
                   + "  FROM productos p"
                   + " WHERE p.touched_at >= ?"
                   + "   AND EXISTS (SELECT 1 FROM scrape_run_site s"
                   + "                WHERE s.scrape_run_id = ?"
                   + "                  AND s.sitio_key = p.sitio_key"
                   + "                  AND s.error IS NULL)";
        jdbc.query(sql, ps -> {
            ps.setObject(1, corrida.startedAt().truncatedTo(ChronoUnit.SECONDS)
                    .atOffset(ZoneOffset.UTC));
            ps.setLong(2, corrida.runId());
        }, rs -> {
            String url   = rs.getString(1);
            String sitio = rs.getString(2);
            if (StringUtils.isNotBlank(url)) urls.add(url);
            if (StringUtils.isNotBlank(sitio)) sitios.add(sitio);
        });
        return new Alcance(urls, sitios);
    }

    private Alcance alcanceDelBatch(List<Product> productos) {
        Set<String> urls   = new LinkedHashSet<>();
        Set<String> sitios = new LinkedHashSet<>();
        for (Product p : productos) {
            if (StringUtils.isBlank(p.url())) continue;
            urls.add(p.url());
            if (StringUtils.isNotBlank(p.sitio())) sitios.add(p.sitio());
        }
        return new Alcance(urls, sitios);
    }

    private int softDeleteAusentes(Set<String> urlsPresentes, String now, Set<String> sitiosPresentes) {
        if (sitiosPresentes.isEmpty()) return 0;
        return jdbc.query("SELECT sp_soft_delete_ausentes(?, ?, ?)", ps -> {
            ps.setArray(1, ps.getConnection().createArrayOf("text", urlsPresentes.toArray()));
            ps.setString(2, now);
            ps.setArray(3, ps.getConnection().createArrayOf("text", sitiosPresentes.toArray()));
        }, rs -> rs.next() ? rs.getInt(1) : 0);
    }

    private void purgarHistorialViejo() {
        LocalDate cutoff = LocalDate.now().minusDays(MAX_HIST_DAYS);
        int deleted = jdbc.update(
                "DELETE FROM precio_historico WHERE fecha < ? " +
                "AND url NOT IN (SELECT url FROM favoritos)",
                ps -> ps.setObject(1, cutoff));
        if (deleted > 0) LOG.debug("[DB] Purged {} entradas historial > 90 dias", deleted);
    }

    @Override
    public UpsertStats upsertParcial(List<Product> productos) {
        return upsertParcial(null, productos, List.of());
    }

    @Override
    public UpsertStats upsertParcial(String sitio, List<Product> productos,
                                     List<SitioCategoriaNodo> arbolDeCategorias) {
        if (productos == null || productos.isEmpty()) return UpsertStats.CERO;
        try {
            return tx.execute(status -> upsertParcialEnTransaccion(sitio, productos, arbolDeCategorias, status));
        } catch (RuntimeException e) {
            LOG.warn("[DB] Error en upsertParcial: {}", e.getMessage());
            return UpsertStats.CERO;
        }
    }

    private UpsertStats upsertParcialEnTransaccion(String sitio, List<Product> productos,
                                                   List<SitioCategoriaNodo> arbolDeCategorias,
                                                   TransactionStatus status) {
        String now   = LocalDateTime.now().format(DT);
        String today = LocalDate.now().format(DATE);
        try {
            sitioCategorias.upsertArbol(sitio, arbolDeCategorias);
            return upsertEnLotes(productos, now, today, false);
        } catch (Exception e) {
            LOG.warn("[DB] Error en upsertParcial: {}", e.getMessage());
            status.setRollbackOnly();
            return UpsertStats.CERO;
        }
    }

    private UpsertStats upsertRun(String rowsJson, boolean includeVisual, boolean vincularCategorias)
            throws Exception {
        List<String> filas = new ArrayList<>();
        jdbc.query("SELECT sp_upsert_run(?::jsonb, ?)", ps -> {
            ps.setString(1, rowsJson);
            ps.setBoolean(2, includeVisual);
        }, rs -> {
            filas.add(rs.getString(1));
        });
        if (filas.isEmpty()) return UpsertStats.CERO;
        if (vincularCategorias) {
            jdbc.queryForObject("SELECT sp_vincular_sitio_categoria(?::jsonb)", Integer.class, rowsJson);
        }
        JsonNode stats = MAPPER.readTree(filas.get(0));
        return new UpsertStats(stats.path("nuevos").asInt(0), stats.path("actualizados").asInt(0),
                stats.path("sinCambios").asInt(0), 0);
    }


    @Override
    public List<Product> cargarProductos() {
        List<Product> result = new ArrayList<>();
        try {
            leerActivos(null, result);
            LOG.info("[DB] Cargados {} productos activos", result.size());
        } catch (Exception e) {
            LOG.error("[DB] Error cargando productos: {}", e.getMessage(), e);
        }
        return result;
    }

    @Override
    public List<Product> cargarProductosPorUrl(Collection<String> urls) {
        if (urls == null || urls.isEmpty()) return new ArrayList<>();
        List<Product> result = new ArrayList<>();
        leerActivos(new ArrayList<>(new LinkedHashSet<>(urls)), result);
        return result;
    }

    private void leerActivos(List<String> urls, List<Product> destino) {
        lectura.executeWithoutResult(status -> {
            destino.clear();
            Map<String, List<String>> talles = cargarMultivalor("producto_talle", "talle", urls);
            Map<String, List<String>> badges = cargarMultivalor("producto_badge", "badge", urls);
            Map<String, Atributos> atributos = AtributosSql.cargar(streaming, urls, categoriasActivas(urls));
            Map<String, Product.VisualAttrs> visuales = VisualSql.cargar(streaming, urls);
            String filtro = urls == null ? "" : " AND url = ANY(?)";
            streaming.query(ProductRowMapper.COLUMNAS + " WHERE activo" + filtro + " ORDER BY precio ASC",
                    ps -> enlazarUrls(ps, urls), rs -> {
                        String url = rs.getString("url");
                        destino.add(ProductRowMapper.map(rs,
                                talles.getOrDefault(url, List.of()),
                                badges.getOrDefault(url, List.of()), siteRegistry,
                                atributos.getOrDefault(url, SinAtributos.INSTANCIA),
                                visuales.getOrDefault(url, Product.VisualAttrs.EMPTY)));
                    });
        });
    }

    private List<String> categoriasActivas(List<String> urls) {
        String filtro = urls == null ? "" : " AND url = ANY(?)";
        List<String> categorias = new ArrayList<>();
        streaming.query("SELECT DISTINCT categoria FROM productos WHERE activo AND categoria IS NOT NULL" + filtro,
                ps -> enlazarUrls(ps, urls), rs -> {
                    categorias.add(rs.getString(1));
                });
        return categorias;
    }

    private static void enlazarUrls(PreparedStatement ps, List<String> urls) throws SQLException {
        if (urls != null) ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray()));
    }

    @Override
    public Map<String, Integer> origenDeCategoriaDelSitioPorUrl() {
        Map<String, Integer> origenes = new HashMap<>();
        try {
            jdbc.query("SELECT p.url, c.origen_id FROM productos p "
                            + "JOIN sitio_categoria c ON c.id = p.sitio_categoria_id WHERE p.activo",
                    rs -> {
                        origenes.put(rs.getString(1), rs.getInt(2));
                    });
        } catch (DataAccessException e) {
            LOG.warn("[DB] No se pudo leer la hoja del sitio de cada producto: {}", e.getMessage());
            origenes.clear();
        }
        return origenes;
    }

    @Override
    public java.util.Optional<Product> obtenerProductoPorKey(String key) {
        if (StringUtils.isBlank(key)) return java.util.Optional.empty();
        try {
            String url = jdbc.query("SELECT url FROM productos WHERE producto_key = ?",
                    ps -> ps.setString(1, key), rs -> rs.next() ? rs.getString(1) : null);
            if (url == null) return java.util.Optional.empty();
            return obtenerProducto(url);
        } catch (Exception e) {
            LOG.error("[DB] Error resolviendo producto_key {}: {}", key, e.getMessage(), e);
            return java.util.Optional.empty();
        }
    }

    @Override
    public java.util.Optional<Product> obtenerProducto(String url) {
        try {
            java.util.Optional<Product> sinAtributos = jdbc.execute((ConnectionCallback<java.util.Optional<Product>>) c -> {
                try (PreparedStatement ps = c.prepareStatement(ProductRowMapper.COLUMNAS + " WHERE url=?")) {
                    ps.setString(1, url);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) return java.util.Optional.empty();
                        return java.util.Optional.of(ProductRowMapper.map(rs,
                                cargarMultivalor(c, "producto_talle", "talle", url),
                                cargarMultivalor(c, "producto_badge", "badge", url), siteRegistry,
                                SinAtributos.INSTANCIA, Product.VisualAttrs.EMPTY));
                    }
                }
            });
            if (sinAtributos.isEmpty()) return sinAtributos;
            Atributos atributos = AtributosSql.cargar(jdbc, List.of(url), categoriaDe(sinAtributos.get())).getOrDefault(url, SinAtributos.INSTANCIA);
            Product.VisualAttrs visual = VisualSql.cargar(jdbc, List.of(url)).getOrDefault(url, Product.VisualAttrs.EMPTY);
            return java.util.Optional.of(sinAtributos.get().toBuilder().atributos(atributos).visual(visual).build());
        } catch (Exception e) {
            LOG.error("[DB] Error obteniendo producto {}: {}", url, e.getMessage(), e);
            return java.util.Optional.empty();
        }
    }

    private static List<String> categoriaDe(Product p) {
        return p.categoria() == null ? List.of() : List.of(p.categoria());
    }

    private Map<String, List<String>> cargarMultivalor(String tabla, String columna, List<String> urls) {
        Map<String, List<String>> porUrl = new HashMap<>();
        String filtro = urls == null ? "" : " WHERE url = ANY(?)";
        streaming.query("SELECT url," + columna + " FROM " + tabla + filtro + " ORDER BY url, posicion",
                ps -> enlazarUrls(ps, urls), rs -> {
            porUrl.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
        });
        return porUrl;
    }

    private List<String> cargarMultivalor(Connection c, String tabla, String columna, String url)
            throws SQLException {
        List<String> valores = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT " + columna + " FROM " + tabla + " WHERE url=? ORDER BY posicion")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) valores.add(rs.getString(1));
            }
        }
        return valores;
    }

    @Override
    public Map<String, ClasificacionBloqueada> cargarClasificacionBloqueada() {
        Map<String, ClasificacionBloqueada> result = new LinkedHashMap<>();
        try {
            jdbc.query("SELECT url,categoria,sub_categoria,marca,genero,rubro FROM productos "
                       + "WHERE bloqueado_por IS NOT NULL", rs -> {
                result.put(rs.getString("url"), new ClasificacionBloqueada(
                        rs.getString("categoria"),
                        StringUtils.defaultString(rs.getString("sub_categoria")),
                        rs.getString("marca"),
                        rs.getString("genero"),
                        rs.getString("rubro")));
            });
        } catch (Exception e) {
            LOG.error("[DB] Error cargando clasificaciones bloqueadas: {}", e.getMessage(), e);
        }
        return result;
    }


    @Override
    public int actualizarMl(List<Product> productos) {
        return actualizarMl(productos, null);
    }

    @Override
    public int actualizarMl(List<Product> productos, Map<String, SegmentoStats> segmentosStats) {
        List<MlColumnas> filas = productos.stream()
                .filter(p -> StringUtils.isNotBlank(p.url()))
                .map(MlColumnas::de).toList();
        if (filas.isEmpty()) return 0;
        return tx.execute(status -> {
            SegmentoPrecioStatsWriter.guardar(jdbc, segmentosStats);
            int[][] actualizados = jdbc.batchUpdate(
                    "UPDATE productos SET ml_score=?, ml_oferta=?, ml_tendencia=?, ml_segment=?, ml_zscore=?, "
                            + "ml_segmento_id=(SELECT t.segmento_id FROM segmento_precio_stats t "
                            + "JOIN segmento sg ON sg.id = t.segmento_id WHERE sg.slug = ? "
                            + "AND t.segmento_id IN (WITH RECURSIVE ruta(id) AS (SELECT productos.segmento_id "
                            + "UNION ALL SELECT sp.padre_id FROM segmento sp JOIN ruta ON sp.id = ruta.id "
                            + "WHERE sp.padre_id IS NOT NULL) SELECT id FROM ruta)) "
                            + "WHERE url=?",
                    filas, filas.size(), (ps, f) -> {
                        ps.setInt(1, f.score());
                        ps.setBoolean(2, f.oferta());
                        ps.setString(3, f.tendencia());
                        ps.setString(4, f.segment());
                        ps.setDouble(5, f.zscore());
                        ps.setString(6, StringUtils.trimToNull(f.segmento()));
                        ps.setString(7, f.url());
                    });
            jdbc.batchUpdate("DELETE FROM producto_badge WHERE url=?", filas, filas.size(),
                    (ps, f) -> ps.setString(1, f.url()));
            List<Object[]> badges = new ArrayList<>();
            for (MlColumnas f : filas) {
                int pos = 0;
                for (String b : f.badges()) {
                    if (StringUtils.isEmpty(b)) continue;
                    badges.add(new Object[]{f.url(), (short) ++pos, b, f.url()});
                }
            }
            jdbc.batchUpdate("INSERT INTO producto_badge (url, posicion, badge) "
                    + "SELECT ?, ?, ? WHERE EXISTS (SELECT 1 FROM productos WHERE url=?)", badges);
            SegmentoPrecioStatsWriter.podar(jdbc, segmentosStats);
            return Arrays.stream(actualizados).flatMapToInt(Arrays::stream).map(n -> n > 0 ? 1 : 0).sum();
        });
    }

    private record MlColumnas(String url, int score, boolean oferta, String tendencia, String segment,
                              double zscore, String segmento, List<String> badges) {
        static MlColumnas de(Product p) {
            Product.MlScore ml = p.ml();
            return new MlColumnas(p.url(),
                    ml != null ? ml.scoreP() : 50,
                    ml != null && ml.ofertaReal(),
                    ml != null && ml.tendencia() != null ? ml.tendencia() : "",
                    ml != null && ml.segment() != null ? ml.segment() : "standard",
                    ml != null ? ml.zScore() : 0.0,
                    ml != null ? ml.segmento() : "",
                    ml != null && ml.badges() != null ? ml.badges() : List.of());
        }
    }

    @Override
    public void actualizarCategoria(String url, String nuevaCategoria) {
        if (url == null || nuevaCategoria == null) return;
        try {
            tx.executeWithoutResult(status -> {
                int filas = jdbc.update("UPDATE productos SET categoria=? WHERE url=? AND bloqueado_por IS NULL", ps -> {
                    ps.setString(1, nuevaCategoria);
                    ps.setString(2, url);
                });
                if (filas > 0) TiposSql.reponerDe(jdbc, TIPOS, List.of(url));
            });
        } catch (Exception e) {
            LOG.warn("[DB] Error actualizando categoria: {}", e.getMessage());
        }
    }

    private int updateNormalizacion(String url, String categoria, String marca,
                                     String genero, List<String> talles, String subCategoria,
                                     boolean respectLock) {
        reemplazarTalles(url, talles);
        String sql = "UPDATE productos SET categoria=?, marca=?, genero=?, sub_categoria=? WHERE url=?"
                + (respectLock ? " AND bloqueado_por IS NULL" : "");
        return jdbc.update(sql, ps -> {
            ps.setString(1, categoria != null ? categoria : "");
            if (StringUtils.isBlank(marca)) ps.setNull(2, java.sql.Types.VARCHAR);
            else ps.setString(2, marca);
            ps.setString(3, genero != null ? genero : "");
            ps.setString(4, StringUtils.trimToNull(subCategoria));
            ps.setString(5, url);
        });
    }

    private void reemplazarTalles(String url, List<String> talles) {
        jdbc.update("DELETE FROM producto_talle WHERE url=?", url);
        if (talles == null || talles.isEmpty()) return;
        List<String> noVacios = talles.stream().filter(StringUtils::isNotBlank).toList();
        if (noVacios.isEmpty()) return;
        short[] posicion = {1};
        jdbc.batchUpdate("INSERT INTO producto_talle (url, posicion, talle) VALUES (?,?,?)",
                noVacios, noVacios.size(), (ps, talle) -> {
                    ps.setString(1, url);
                    ps.setShort(2, posicion[0]++);
                    ps.setString(3, talle);
                });
    }

    @Override
    public Set<String> actualizarNormalizaciones(List<Normalizacion> filas) {
        List<Normalizacion> validas = filas.stream().filter(f -> StringUtils.isNotBlank(f.url())).toList();
        if (validas.isEmpty()) return Set.of();
        return tx.execute(status -> {
            int[][] conteos = jdbc.batchUpdate(
                    "UPDATE productos SET categoria=?, marca=?, genero=?, "
                            + "sub_categoria=(SELECT s.nombre FROM sub_categoria s WHERE s.nombre=?), "
                            + "rubro=COALESCE(NULLIF(?, ''), rubro), "
                            + "deporte=COALESCE(deporte, (SELECT d.codigo FROM deporte d WHERE d.codigo=?)) "
                            + "WHERE url=? AND bloqueado_por IS NULL",
                    validas, filasPorLote, (ps, f) -> {
                        ps.setString(1, StringUtils.defaultString(f.categoria()));
                        if (StringUtils.isBlank(f.marca())) ps.setNull(2, java.sql.Types.VARCHAR);
                        else ps.setString(2, f.marca());
                        ps.setString(3, StringUtils.defaultString(f.genero()));
                        ps.setString(4, StringUtils.trimToNull(f.subCategoria()));
                        ps.setString(5, StringUtils.defaultString(f.rubro()));
                        ps.setString(6, StringUtils.trimToNull(f.deporte()));
                        ps.setString(7, f.url());
                    });
            Set<String> actualizadas = new LinkedHashSet<>();
            int i = 0;
            for (int[] lote : conteos) {
                for (int n : lote) {
                    if (n == java.sql.Statement.SUCCESS_NO_INFO) {
                        throw new IllegalStateException(
                                "The driver did not report per-row update counts for the normalisation batch");
                    }
                    if (n > 0) actualizadas.add(validas.get(i).url());
                    i++;
                }
            }
            reemplazarTalles(validas.stream()
                    .filter(f -> f.talles() != null && actualizadas.contains(f.url())).toList());
            TiposSql.reponerDe(jdbc, TIPOS, actualizadas);
            return actualizadas;
        });
    }

    @Override
    public void compactarTrasEscrituraMasiva() {
        jdbc.execute("VACUUM (ANALYZE) productos");
    }

    private void reemplazarTalles(List<Normalizacion> filas) {
        if (filas.isEmpty()) return;
        jdbc.batchUpdate("DELETE FROM producto_talle WHERE url=?", filas, filasPorLote,
                (ps, f) -> ps.setString(1, f.url()));
        List<Object[]> nuevos = new ArrayList<>();
        for (Normalizacion f : filas) {
            short posicion = 0;
            for (String talle : f.talles()) {
                if (StringUtils.isBlank(talle)) continue;
                nuevos.add(new Object[]{f.url(), ++posicion, talle});
            }
        }
        if (!nuevos.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO producto_talle (url, posicion, talle) VALUES (?,?,?)", nuevos);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean aplicarReclasificacionAuditada(String url, String categoria, String marca,
                                                   String genero, List<String> talles, String subCategoria,
                                                   Product previo, String actor) {
        if (url == null) return false;
        String sitioKey = SiteClassification.sitioKey(previo != null ? previo.sitio() : "");
        String rubroPrevio = previo != null ? previo.rubro() : null;
        String rubro = rubroResolver.resolver(sitioKey, categoria, rubroPrevio, subCategoria);
        java.time.OffsetDateTime ahora = Timestamps.now();

        try {
            int rows = updateNormalizacion(url, categoria, marca, genero, talles, subCategoria, false);
            if (rows != 1) {
                Sql.marcarRollback();
                return false;
            }
            TiposSql.reponerDe(jdbc, TIPOS, List.of(url));
            jdbc.update("UPDATE productos SET rubro=?, bloqueado_por=?, bloqueado_at=? WHERE url=?", ps -> {
                ps.setString(1, rubro != null ? rubro : "indumentaria");
                ps.setString(2, StringUtils.isNotBlank(actor) ? actor : "local");
                ps.setObject(3, ahora);
                ps.setString(4, url);
            });
            jdbc.update(
                    "INSERT INTO agent_reclassify_audit " +
                    "(url, categoria_antes, categoria_despues, marca_antes, marca_despues, " +
                    "genero_antes, genero_despues, sub_categoria_antes, sub_categoria_despues, " +
                    "applied_at, applied_by) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?,?)", ps -> {
                ps.setString(1, url);
                ps.setString(2, previo != null && previo.categoria() != null ? previo.categoria() : "");
                ps.setString(3, categoria != null ? categoria : "");
                ps.setString(4, previo != null && previo.marca() != null ? previo.marca() : "");
                ps.setString(5, marca != null ? marca : "");
                ps.setString(6, previo != null && previo.genero() != null ? previo.genero() : "");
                ps.setString(7, genero != null ? genero : "");
                ps.setString(8, previo != null && previo.subCategoria() != null ? previo.subCategoria() : "");
                ps.setString(9, subCategoria != null ? subCategoria : "");
                ps.setObject(10, ahora);
                ps.setString(11, StringUtils.isNotBlank(actor) ? actor : "local");
            });
            return true;
        } catch (Exception e) {
            LOG.error("[DB] Error en aplicarReclasificacionAuditada, rollback: {}", e.getMessage(), e);
            Sql.marcarRollback();
            return false;
        }
    }

    @Override
    public long contarEmbeddings() {
        try {
            return jdbc.query("SELECT COUNT(*) FROM image_embeddings", rs -> rs.next() ? rs.getLong(1) : 0L);
        } catch (DataAccessException e) {
            LOG.error("[DB] Error al contar image_embeddings", e);
            return 0L;
        }
    }

    @Override
    public void marcarDescontinuado(String url) {
        try {
            jdbc.update("UPDATE productos SET activo=false WHERE url=?", url);
        } catch (Exception e) {
            LOG.warn("[DB] Error marcando descontinuado: {}", e.getMessage());
        }
    }

    @Override
    public boolean estaBloqueado(String url) {
        try {
            return jdbc.query("SELECT 1 FROM productos WHERE url=? AND bloqueado_por IS NOT NULL",
                    ps -> ps.setString(1, url), ResultSet::next);
        } catch (Exception e) {
            LOG.warn("[DB] Error consultando bloqueo de {}: {}", url, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean esProductoActivo(String url) {
        try {
            return jdbc.query("SELECT activo FROM productos WHERE url=?",
                    ps -> ps.setString(1, url), rs -> rs.next() && rs.getBoolean(1));
        } catch (Exception e) {
            LOG.warn("[DB] Error consultando activo: {}", e.getMessage());
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void limpiarProductos() {
        Sql.traducir(() -> limpiarProductosSql());
    }

    private void limpiarProductosSql() {
        Long bloqueantes = jdbc.query("SELECT COUNT(*) FROM favoritos f JOIN productos p ON p.url = f.url",
                rs -> {
                    rs.next();
                    return rs.getLong(1);
                });
        if (bloqueantes != null && bloqueantes > 0) {
            throw new FavoritosProtegidosException(bloqueantes);
        }
        jdbc.update("DELETE FROM productos");
        jdbc.update("DELETE FROM categoria_stats");
        LOG.info("[DB] Catálogo, historial y stats de categorías eliminados.");
    }
}

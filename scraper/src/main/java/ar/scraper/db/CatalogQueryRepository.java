package ar.scraper.db;

import ar.scraper.classification.SiteRegistry;
import ar.scraper.catalog.CatalogCursor;
import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CatalogKeysetPage;
import ar.scraper.catalog.CatalogPage;
import ar.scraper.catalog.CatalogQueryPort;
import ar.scraper.catalog.CatalogResumen;
import ar.scraper.catalog.EstadoStock;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.catalog.ArbolDeCategorias;
import ar.scraper.catalog.ArbolDeSegmentos;
import ar.scraper.catalog.EscalaDePrecios;
import ar.scraper.catalog.Facets;
import ar.scraper.catalog.SegmentoFaceta;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.SinAtributos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

@Repository
class CatalogQueryRepository implements CatalogQueryPort {

    private static final Logger LOG = LoggerFactory.getLogger(CatalogQueryRepository.class);

    private final JdbcTemplate jdbc;
    private final SiteRegistry siteRegistry;
    private final PoliticaStock politicaStock;

    private static final String SIN_STOCK = "(p.en_stock = false AND p.stock_chequeado_at >= ?)";

    CatalogQueryRepository(DataSource dataSource, SiteRegistry siteRegistry) {
        this(dataSource, siteRegistry, PoliticaStock.porDefecto());
    }

    @Autowired
    CatalogQueryRepository(DataSource dataSource, SiteRegistry siteRegistry, ObjectProvider<PoliticaStock> politica) {
        this(dataSource, siteRegistry, politica.getIfAvailable(PoliticaStock::porDefecto));
    }

    CatalogQueryRepository(DataSource dataSource, SiteRegistry siteRegistry, PoliticaStock politicaStock) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.siteRegistry = siteRegistry;
        this.politicaStock = politicaStock;
    }

    private int rankDe(Product p) {
        return politicaStock.estado(p) == EstadoStock.SIN_STOCK ? 1 : 0;
    }

    private Object corteParam() {
        return politicaStock.corte().atOffset(ZoneOffset.UTC);
    }

    private Where tier(Where base, boolean sinStock) {
        List<Object> params = new ArrayList<>(base.params());
        params.add(corteParam());
        String condicion = sinStock ? SIN_STOCK : "NOT COALESCE(" + SIN_STOCK + ", false)";
        return new Where(base.sql() + " AND " + condicion, params);
    }

    @Override
    public CatalogPage buscar(CatalogFilter filtro, String orden, int page, int size) {
        return buscar(filtro, orden, page, size, Optional.empty());
    }

    @Override
    public CatalogPage buscar(CatalogFilter filtro, String orden, int page, int size, Optional<Instant> desde) {
        Where where = construirWhere(filtro, cotaDe(desde));
        try {
            int total = contarTotal(filtro, cotaDe(desde), where);
            int paginaClamped = Math.max(page, 1);
            int offset = (int) Math.min((long) (paginaClamped - 1) * size, Math.max(total, 0));

            List<Product> productos = leerPagina(where, orden, size, offset, total, filtro.excluirSinStockDesde() == null, usaTrigrama(filtro));
            return new CatalogPage(productos, total);
        } catch (Exception e) {
            LOG.error("[DB] Error consultando el catálogo: {}", e.getMessage(), e);
            return new CatalogPage(List.of(), 0);
        }
    }

    @Override
    public CatalogKeysetPage buscarPorCursor(CatalogFilter filtro, String orden, CatalogCursor cursor, int size,
                                             Optional<Instant> desde) {
        if (!CatalogCursor.admite(orden)) {
            throw new IllegalArgumentException("orden sin soporte de cursor: " + orden);
        }
        boolean desc = "precio_desc".equals(orden);
        Where base = construirWhere(filtro, cotaDe(desde));
        boolean sinTier1 = filtro.excluirSinStockDesde() != null;
        boolean cercar = usaTrigrama(filtro);
        String cmp = desc ? "<" : ">";
        String dir = desc ? "DESC" : "ASC";
        String orderBy = "ORDER BY p.precio " + dir + ", p.url " + dir;
        int limite = Math.max(1, size);
        try {
            List<Product> filas = new ArrayList<>();
            boolean enTier1 = cursor != null && cursor.rank() >= 1;
            if (!enTier1) {
                Where t0 = tier(base, false);
                if (cursor != null) {
                    List<Object> params = new ArrayList<>(t0.params());
                    params.add(cursor.precio());
                    params.add(cursor.url());
                    t0 = new Where(t0.sql() + " AND (p.precio, p.url) " + cmp + " (?, ?)", params);
                }
                filas.addAll(leerUrlsYProductos(t0, orderBy, limite + 1, 0, cercar));
            }
            if (!sinTier1 && filas.size() <= limite) {
                Where t1 = tier(base, true);
                if (enTier1) {
                    List<Object> params = new ArrayList<>(t1.params());
                    params.add(cursor.precio());
                    params.add(cursor.url());
                    t1 = new Where(t1.sql() + " AND (p.precio, p.url) " + cmp + " (?, ?)", params);
                }
                filas.addAll(leerUrlsYProductos(t1, orderBy, limite + 1 - filas.size(), 0, cercar));
            }
            if (filas.size() <= limite) return new CatalogKeysetPage(filas, null);
            List<Product> pagina = List.copyOf(filas.subList(0, limite));
            Product ultimo = pagina.get(limite - 1);
            return new CatalogKeysetPage(pagina, new CatalogCursor(rankDe(ultimo), ultimo.precio(), ultimo.url()));
        } catch (Exception e) {
            LOG.error("[DB] Error consultando el catálogo por cursor: {}", e.getMessage(), e);
            return new CatalogKeysetPage(List.of(), null);
        }
    }

    @Override
    public Facets facetas() {
        return facetas(Optional.empty());
    }

    @Override
    public Facets facetas(Optional<Instant> desde) {
        Cota cota = cotaDe(desde);
        try {
            Map<String, Long> talles = ar.scraper.catalog.TalleOrder.sortTalles(
                    contarHija("producto_talle", "talle", cota));
            Map<String, Long> badges = contarHija("producto_badge", "badge", cota);

            Conteos conteos = contarProductosPorFaceta(cota);
            List<Map<String, Long>> filas = conteos.porFaceta();

            Map<String, Long> generos = filas.get(0);
            Map<String, Long> categorias = filas.get(1);
            Map<String, Long> marcas = filas.get(2);
            Map<String, Long> subCategorias = ordenarPorClave(filas.get(3));
            Map<String, Long> fits = filas.get(4);
            Map<String, Long> estampados = filas.get(5);
            Map<String, Long> escotes = filas.get(6);
            Map<String, Long> colores = filas.get(7);

            return new Facets(
                    talles, generos, categorias, marcas, badges, subCategorias,
                    fits, estampados, escotes, colores, filas.get(8), segmentos(filas.get(9)),
                    ArbolDeCategorias.armar(conteos.hojas()), EscalaDePrecios.armar(conteos.porFranja()));
        } catch (Exception e) {
            LOG.error("[DB] Error calculando facetas: {}", e.getMessage(), e);
            return new Facets(
                    Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(),
                    Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of());
        }
    }

    private List<SegmentoFaceta> segmentos(Map<String, Long> porId) {
        Map<Integer, Long> directos = new HashMap<>();
        porId.forEach((id, n) -> directos.put(Integer.valueOf(id), n));
        List<ArbolDeSegmentos.Nodo> nodos = jdbc.query("SELECT id, padre_id, slug, etiqueta FROM segmento",
                (rs, i) -> new ArbolDeSegmentos.Nodo(rs.getInt(1), (Integer) rs.getObject(2),
                        rs.getString(3), rs.getString(4)));
        return ArbolDeSegmentos.armar(nodos, directos);
    }

    private Conteos contarProductosPorFaceta(Cota cota) {
        String[] exprs = FACET_EXPRS;
        List<String> columnas = new ArrayList<>(List.of(exprs));
        int rubro = columnas.size();
        columnas.add(RUBRO_EXPR);
        int franja = columnas.size();
        columnas.add(FRANJA_EXPR);

        List<String> claves = new ArrayList<>(columnas.size());
        StringBuilder groupingSets = new StringBuilder();
        for (int i = 0; i < columnas.size(); i++) claves.add("k" + i);
        for (int i = 0; i < exprs.length; i++) groupingSets.append("(k").append(i).append("), ");
        groupingSets.append("(k").append(rubro).append(", k").append(CATEGORIA).append(", k").append(SUB_CATEGORIA)
                .append("), (k").append(franja).append(')');

        String todas = String.join(", ", claves);
        String sql = "SELECT GROUPING(" + todas + ") AS agrupado, " + todas + ", COUNT(*) AS cnt FROM (SELECT "
                + joinAliased(columnas) + " FROM productos " + JOINS_VISUAL
                + " WHERE activo" + cota.sqlAnd("") + ") x"
                + " GROUP BY GROUPING SETS (" + groupingSets + ")";

        List<Map<String, Long>> crudo = new ArrayList<>(exprs.length);
        for (int i = 0; i < exprs.length; i++) crudo.add(new java.util.LinkedHashMap<>());
        List<List<Map.Entry<String, Long>>> porFaceta = new ArrayList<>(exprs.length);
        for (int i = 0; i < exprs.length; i++) porFaceta.add(new ArrayList<>());
        List<ArbolDeCategorias.Hoja> hojas = new ArrayList<>();
        Map<Integer, Long> porFranja = new HashMap<>();

        Map<Integer, Integer> facetaPorMascara = new HashMap<>();
        for (int i = 0; i < exprs.length; i++) facetaPorMascara.put(mascara(columnas.size(), i), i);
        int mascaraArbol = mascara(columnas.size(), rubro, CATEGORIA, SUB_CATEGORIA);
        int mascaraFranja = mascara(columnas.size(), franja);

        int cntCol = columnas.size() + 2;
        jdbc.query(sql, ps -> cota.bind(ps, 1), rs -> {
            int agrupado = rs.getInt(1);
            long n = rs.getLong(cntCol);
            if (agrupado == mascaraArbol) {
                hojas.add(new ArbolDeCategorias.Hoja(rs.getString(CATEGORIA + 2), rs.getString(rubro + 2),
                        rs.getString(SUB_CATEGORIA + 2), n));
                return;
            }
            if (agrupado == mascaraFranja) {
                int indice = rs.getInt(franja + 2);
                if (!rs.wasNull()) porFranja.put(indice, n);
                return;
            }
            int faceta = facetaPorMascara.get(agrupado);
            String clave = rs.getString(faceta + 2);
            if (StringUtils.isNotBlank(clave)) porFaceta.get(faceta).add(Map.entry(clave, n));
        });
        for (int i = 0; i < exprs.length; i++) {
            List<Map.Entry<String, Long>> entradas = porFaceta.get(i);
            entradas.sort(Comparator
                    .<Map.Entry<String, Long>>comparingLong(Map.Entry::getValue).reversed()
                    .thenComparing(Map.Entry::getKey));
            Map<String, Long> destino = crudo.get(i);
            for (Map.Entry<String, Long> e : entradas) destino.put(e.getKey(), e.getValue());
        }
        return new Conteos(crudo, hojas, porFranja);
    }

    private record Conteos(List<Map<String, Long>> porFaceta, List<ArbolDeCategorias.Hoja> hojas,
                           Map<Integer, Long> porFranja) {
    }

    private static int mascara(int columnas, int... agrupadas) {
        int mascara = (1 << columnas) - 1;
        for (int i : agrupadas) mascara &= ~(1 << (columnas - 1 - i));
        return mascara;
    }

    private static String joinAliased(List<String> exprs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < exprs.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(exprs.get(i)).append(" AS k").append(i);
        }
        return sb.toString();
    }

    private static final String JOINS_VISUAL =
            "LEFT JOIN producto_visual pv ON pv.url = productos.url "
                    + "LEFT JOIN fit lf ON lf.id = pv.fit_id "
                    + "LEFT JOIN estampado le ON le.id = pv.estampado_id "
                    + "LEFT JOIN escote ls ON ls.id = pv.escote_id "
                    + "LEFT JOIN color lc ON lc.id = pv.color_id";

    private static final String[] FACET_EXPRS = {
            "lower(btrim(genero))",
            "upper(left(btrim(categoria),1)) || lower(substr(btrim(categoria),2))",
            "btrim(marca)",
            "btrim(sub_categoria)",
            "btrim(lf.nombre)",
            "btrim(le.nombre)",
            "btrim(ls.nombre)",
            "btrim(lc.nombre)",
            "btrim(deporte)",
            "productos.segmento_id",
    };

    private static final int CATEGORIA = 1;
    private static final int SUB_CATEGORIA = 3;
    private static final String RUBRO_EXPR = "coalesce(nullif(lower(btrim(rubro)),''),'indumentaria')";
    private static final String FRANJA_EXPR =
            "CASE WHEN precio > 0 THEN width_bucket((precio / GREATEST(cantidad_unidades, 1))::float8, ARRAY["
                    + EscalaDePrecios.cortes().stream().map(String::valueOf).collect(Collectors.joining(","))
                    + "]::float8[]) END";

    @Override
    public CatalogResumen resumen() {
        return resumen(Optional.empty());
    }

    @Override
    public CatalogResumen resumen(Optional<Instant> desde) {
        Cota cota = cotaDe(desde);
        double min = 0, max = 0;
        long conteoGymrat = 0, conteoPacks = 0;
        int total = 0;
        Map<String, Long> porSitio = new java.util.LinkedHashMap<>();
        Map<String, Long> rubros = new java.util.LinkedHashMap<>();
        try {
            Agregado agregado = jdbc.query(
                    "SELECT coalesce(min(precio),0), coalesce(max(precio),0), COUNT(*), "
                            + "count(*) FILTER (WHERE gymrat), count(*) FILTER (WHERE cantidad_unidades > 1) "
                            + "FROM productos WHERE activo" + cota.sqlAnd(""),
                    ps -> cota.bind(ps, 1),
                    rs -> rs.next()
                            ? new Agregado(rs.getDouble(1), rs.getDouble(2), rs.getInt(3), rs.getLong(4), rs.getLong(5))
                            : null);
            if (agregado != null) {
                min = agregado.min();
                max = agregado.max();
                total = agregado.total();
                conteoGymrat = agregado.gymrat();
                conteoPacks = agregado.packs();
            }
            porSitio = contar("sitio", cota);
            rubros = contar("coalesce(nullif(btrim(rubro),''),'indumentaria')", cota);
        } catch (Exception e) {
            LOG.error("[DB] Error calculando el resumen del catálogo: {}", e.getMessage(), e);
        }
        return new CatalogResumen(min, max, porSitio, rubros, conteoGymrat, conteoPacks, total);
    }

    private record Agregado(double min, double max, int total, long gymrat, long packs) {
    }

    private Map<String, Long> contar(String expresion, Cota cota) {
        Map<String, Long> conteo = new java.util.LinkedHashMap<>();
        String sql = "SELECT " + expresion + " AS clave, COUNT(*) FROM productos "
                + "WHERE activo AND coalesce(btrim(" + expresion + "), '') <> ''"
                + cota.sqlAnd("")
                + " GROUP BY 1 ORDER BY 2 DESC, 1 ASC";
        jdbc.query(sql, ps -> cota.bind(ps, 1), rs -> {
            conteo.put(rs.getString(1), rs.getLong(2));
        });
        return conteo;
    }

    private Map<String, Long> contarHija(String tabla, String columna, Cota cota) {
        Map<String, Long> conteo = new java.util.LinkedHashMap<>();
        String sql = "SELECT btrim(h." + columna + ") AS clave, COUNT(*) FROM " + tabla + " h "
                + "JOIN productos p ON p.url = h.url "
                + "WHERE p.activo AND btrim(h." + columna + ") <> ''"
                + cota.sqlAnd("p.")
                + " GROUP BY 1 ORDER BY 2 DESC, 1 ASC";
        jdbc.query(sql, ps -> cota.bind(ps, 1), rs -> {
            conteo.put(rs.getString(1), rs.getLong(2));
        });
        return conteo;
    }

    private static Map<String, Long> ordenarPorClave(Map<String, Long> conteo) {
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        conteo.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    private record Where(String sql, List<Object> params) {
    }

    private record Cota(Optional<Instant> desde) {

        static final Cota SIN_COTA = new Cota(Optional.empty());

        String sqlAnd(String alias) {
            return desde.isEmpty() ? "" : " AND " + alias + "touched_at < ?";
        }

        int bind(PreparedStatement ps, int idx) throws SQLException {
            if (desde.isEmpty()) return idx;
            ps.setObject(idx, desde.get().truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC));
            return idx + 1;
        }
    }

    private static Cota cotaDe(Optional<Instant> desde) {
        return desde == null || desde.isEmpty() ? Cota.SIN_COTA : new Cota(desde);
    }

    private Where construirWhere(CatalogFilter f) {
        return construirWhere(f, Cota.SIN_COTA);
    }

    private Where construirWhere(CatalogFilter f, Cota cota) {
        List<String> cond = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        cond.add("p.activo");
        if (cota.desde().isPresent()) {
            cond.add("p.touched_at < ?");
            params.add(cota.desde().get().truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.UTC));
        }

        if (noVacio(f.sitio())) {
            cond.add("lower(coalesce(p.sitio,'')) = lower(?)");
            params.add(f.sitio());
        }
        if (noVacia(f.talles())) {
            cond.add("EXISTS (SELECT 1 FROM producto_talle t WHERE t.url = p.url "
                    + "AND lower(t.talle) = ANY(?))");
            params.add(new TextArray(enMinusculas(f.talles())));
        }
        if (noVacia(f.marcas())) {
            List<String> marcas = enMinusculas(f.marcas());
            if (marcas.size() == 1) {
                cond.add("lower(coalesce(p.marca,'')) = ?");
                params.add(marcas.get(0));
            } else {
                cond.add("lower(coalesce(p.marca,'')) = ANY(?)");
                params.add(new TextArray(marcas));
            }
        }
        if (noVacio(f.badge())) {
            cond.add("EXISTS (SELECT 1 FROM producto_badge b WHERE b.url = p.url "
                    + "AND b.badge = lower(?))");
            params.add(f.badge());
        }
        if (noVacio(f.segment())) {
            cond.add("lower(coalesce(nullif(p.ml_segment,''),'standard')) = lower(?)");
            params.add(f.segment());
        }
        if (noVacio(f.rubro())) {
            cond.add("lower(coalesce(nullif(p.rubro,''),'indumentaria')) = lower(?)");
            params.add(f.rubro());
        }
        if (Boolean.TRUE.equals(f.gymrat())) {
            cond.add("p.gymrat");
        }
        if (f.excluirSinStockDesde() != null) {
            cond.add("(p.en_stock IS DISTINCT FROM FALSE OR p.stock_chequeado_at IS NULL OR p.stock_chequeado_at < ?)");
            params.add(f.excluirSinStockDesde().atOffset(ZoneOffset.UTC));
        }
        if (noVacio(f.deporte())) {
            cond.add("p.deporte = ?");
            params.add(f.deporte().trim());
        }
        if (noVacio(f.segmento())) {
            cond.add("p.segmento_id = ANY(?)");
            params.add(new IntArray(nodosDesde(f.segmento().trim())));
        }
        if (Boolean.TRUE.equals(f.pack())) {
            cond.add("p.cantidad_unidades > 1");
        }
        if (f.precioMin() != null) {
            cond.add("(p.precio / GREATEST(p.cantidad_unidades, 1)) >= ?");
            params.add(f.precioMin());
        }
        if (f.precioMax() != null) {
            cond.add("(p.precio / GREATEST(p.cantidad_unidades, 1)) <= ?");
            params.add(f.precioMax());
        }
        if (noVacio(f.genero())) {
            cond.add("lower(coalesce(p.genero,'')) = lower(?)");
            params.add(f.genero());
        }
        if (noVacia(f.categorias())) {
            cond.add("EXISTS (SELECT 1 FROM unnest(?) AS sel(v) WHERE "
                    + "lower(coalesce(p.categoria,'')) = sel.v "
                    + "OR lower(coalesce(p.categoria,'')) LIKE sel.v || ' %' "
                    + "OR sel.v LIKE lower(coalesce(p.categoria,'')) || ' %')");
            params.add(new TextArray(escaparLike(enMinusculas(f.categorias()))));
        }
        if (noVacia(f.excluirCategorias())) {
            cond.add("(p.categoria IS NULL OR lower(btrim(p.categoria)) <> ALL(?))");
            params.add(new TextArray(enMinusculas(f.excluirCategorias())));
        }
        if (noVacia(f.subCategorias())) {
            cond.add("lower(coalesce(p.sub_categoria,'')) = ANY(?)");
            params.add(new TextArray(enMinusculas(f.subCategorias())));
        }
        agregarVisual(cond, params, "fit_id", "fit", f.fit());
        agregarVisual(cond, params, "estampado_id", "estampado", f.estampado());
        agregarVisual(cond, params, "escote_id", "escote", f.escote());
        agregarVisual(cond, params, "color_id", "color", f.colorDominante());

        BusquedaSql busqueda = BusquedaSql.de(f.q());
        if (!busqueda.condicion().isEmpty()) {
            cond.add(busqueda.condicion());
            params.addAll(busqueda.params());
        }
        return new Where(String.join("\n  AND ", cond), params);
    }

    private void agregarVisual(List<String> cond, List<Object> params, String columnaId, String lookup, String valor) {
        if (!noVacio(valor)) return;
        cond.add("EXISTS (SELECT 1 FROM producto_visual v JOIN " + lookup + " l ON l.id = v." + columnaId
                + " WHERE v.url = p.url AND lower(l.nombre) = lower(?))");
        params.add(valor);
    }

    private String orderBy(String orden) {
        return switch (orden != null ? orden : "precio_asc") {
            case "precio_desc" -> "ORDER BY p.precio DESC, p.url ASC";
            case "nombre_asc", "nombre" -> "ORDER BY lower(coalesce(p.nombre,'')) ASC, p.url ASC";
            case "composite", "ml_score" -> "ORDER BY p.ml_score DESC, p.url ASC";
            case "mercado_asc" -> "ORDER BY p.ml_score ASC NULLS LAST, p.url ASC";
            case "baja_historica" -> ORDER_BY_BAJA_HISTORICA;
            case "desc_pct" -> "ORDER BY " + PCT_DESCUENTO + " DESC NULLS LAST, p.url ASC";
            default -> "ORDER BY p.precio ASC, p.url ASC";
        };
    }

    private static final String ORDER_BY_BAJA_HISTORICA =
            "ORDER BY (h.mx - p.precio) / NULLIF(h.mx, 0) DESC NULLS LAST, p.url ASC";

    private static String sqlUrls(Where where, String orderBy, boolean cercar) {
        String pagina = "\n" + orderBy + "\nLIMIT ? OFFSET ?";
        if (ORDER_BY_BAJA_HISTORICA.equals(orderBy)) {
            return "WITH c AS MATERIALIZED (SELECT p.url, p.precio FROM productos p WHERE " + where.sql() + "), "
                    + "maximos AS (SELECT c.url, max(ph.precio) AS mx FROM c "
                    + "JOIN precio_historico ph ON ph.url = c.url GROUP BY c.url) "
                    + "SELECT p.url FROM c p LEFT JOIN maximos h ON h.url = p.url" + pagina;
        }
        String desde = cercar
                ? "(SELECT p.* FROM productos p WHERE " + where.sql() + " OFFSET 0) p"
                : "productos p WHERE " + where.sql();
        return "SELECT p.url FROM " + desde + pagina;
    }

    private static final String PCT_DESCUENTO = "((p.precio_orig - p.precio) / p.precio_orig)";

    private int contarTotal(CatalogFilter filtro, Cota cota, Where where) {
        Instant corte = filtro.excluirSinStockDesde();
        if (corte == null) return contar(where);
        Where resto = construirWhere(filtro.conExcluirSinStock(null), cota);
        if (!resto.sql().equals(construirWhere(CatalogFilter.todo(), cota).sql())) return contar(where);
        List<Object> params = new ArrayList<>(resto.params());
        params.add(corte.atOffset(ZoneOffset.UTC));
        Where excluidas = new Where(resto.sql() + "\n  AND p.en_stock = false AND p.stock_chequeado_at >= ?", params);
        return contar(resto) - contar(excluidas);
    }

    private int contar(Where where) {
        String sql = "SELECT COUNT(*) FROM productos p WHERE " + where.sql();
        return jdbc.query(sql, ps -> bind(ps, where.params()), rs -> rs.next() ? rs.getInt(1) : 0);
    }

    private List<Product> leerPagina(Where where, String orden, int size, int offset, int total, boolean conTier1, boolean cercar) {
        String orderBy = orderBy(orden);
        List<Product> filas = new ArrayList<>(leerUrlsYProductos(tier(where, false), orderBy, size, offset, cercar));
        if (!conTier1 || filas.size() >= size) return filas;
        int cuenta1 = contar(tier(where, true));
        if (cuenta1 == 0) return filas;
        int cuenta0 = Math.max(0, total - cuenta1);
        filas.addAll(leerUrlsYProductos(tier(where, true), orderBy, size - filas.size(), Math.max(0, offset - cuenta0), cercar));
        return filas;
    }

    private static boolean usaTrigrama(CatalogFilter filtro) {
        return BusquedaSql.de(filtro.q()).usaTrigrama();
    }

    private List<Product> leerUrlsYProductos(Where where, String orderBy, int size, int offset, boolean cercar) {
        List<String> urls = new ArrayList<>();
        jdbc.query(sqlUrls(where, orderBy, cercar), ps -> {
            int i = bind(ps, where.params());
            ps.setInt(i++, size);
            ps.setInt(i, offset);
        }, rs -> {
            urls.add(rs.getString(1));
        });
        if (urls.isEmpty()) return List.of();

        Map<String, List<String>> talles = multivalor("producto_talle", "talle", urls);
        Map<String, List<String>> badges = multivalor("producto_badge", "badge", urls);

        Map<String, Product.VisualAttrs> visuales = VisualSql.cargar(jdbc, urls);

        Map<String, Product> porUrl = new HashMap<>();
        jdbc.query(ProductRowMapper.COLUMNAS + " WHERE url = ANY(?)",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray())),
                rs -> {
                    String url = rs.getString("url");
                    porUrl.put(url, ProductRowMapper.map(rs,
                            talles.getOrDefault(url, List.of()),
                            badges.getOrDefault(url, List.of()), siteRegistry,
                            SinAtributos.INSTANCIA, visuales.getOrDefault(url, Product.VisualAttrs.EMPTY)));
                });

        List<Product> pagina = new ArrayList<>(urls.size());
        for (String url : urls) {
            Product p = porUrl.get(url);
            if (p != null) pagina.add(p);
        }
        return pagina;
    }

    private Map<String, List<String>> multivalor(String tabla, String columna, List<String> urls) {
        Map<String, List<String>> porUrl = new HashMap<>();
        jdbc.query("SELECT url," + columna + " FROM " + tabla + " WHERE url = ANY(?) ORDER BY url, posicion",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray())),
                rs -> {
                    porUrl.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                });
        return porUrl;
    }

    private record IntArray(List<Integer> valores) {
    }

    private List<Integer> nodosDesde(String slug) {
        return jdbc.queryForList(SQL_NODOS_DESDE, Integer.class, slug);
    }

    private static final String SQL_NODOS_DESDE =
            "WITH RECURSIVE bajo(id) AS (SELECT s.id FROM segmento s WHERE s.slug = ? "
                    + "UNION ALL SELECT h.id FROM segmento h JOIN bajo ON h.padre_id = bajo.id) SELECT id FROM bajo";

    private int bind(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof TextArray arr) {
                ps.setArray(i++, ps.getConnection().createArrayOf("text", arr.valores().toArray()));
            } else if (p instanceof IntArray arr) {
                ps.setArray(i++, ps.getConnection().createArrayOf("integer", arr.valores().toArray()));
            } else {
                ps.setObject(i++, p);
            }
        }
        return i;
    }

    private static boolean noVacio(String s) {
        return StringUtils.isNotBlank(s);
    }

    private static boolean noVacia(List<String> l) {
        return l != null && !l.isEmpty();
    }

    private static List<String> enMinusculas(List<String> valores) {
        List<String> out = new ArrayList<>(valores.size());
        for (String v : valores) out.add(v != null ? v.toLowerCase(Locale.ROOT) : "");
        return out;
    }

    private static String escaparLike(String valor) {
        return valor.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<String> escaparLike(List<String> valores) {
        List<String> out = new ArrayList<>(valores.size());
        for (String v : valores) out.add(escaparLike(v));
        return out;
    }
}

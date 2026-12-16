package ar.scraper.web;

import ar.scraper.busqueda.BusquedaPorPalabras;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.aggregator.grouping.ProductGroup;
import ar.scraper.json.ProductJson;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.cache.CatalogoDerivadoCache.GruposKey;
import org.apache.commons.lang3.StringUtils;
import ar.scraper.api.ApiResponse;
import ar.scraper.api.LogSafe;
import ar.scraper.api.PageMeta;
import ar.scraper.web.dto.ComparadorDtos;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

@RestController
@RequestMapping("/api")
public class ComparadorController {

    private static final org.slf4j.Logger LOG =
        org.slf4j.LoggerFactory.getLogger(ComparadorController.class);

    private static final java.net.http.HttpClient HTTP = java.net.http.HttpClient.newBuilder()
        .connectTimeout(java.time.Duration.ofSeconds(8))
        .build();

    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
        new com.fasterxml.jackson.databind.ObjectMapper();

    private static final java.util.regex.Pattern SLUG_NO_PERMITIDO =
        java.util.regex.Pattern.compile("[^a-z0-9\\s-]");
    private static final java.util.regex.Pattern SLUG_ESPACIOS =
        java.util.regex.Pattern.compile("\\s+");

    private final ScraperService service;
    private final ar.scraper.catalog.PreciosExternosPort preciosExternos;
    private final CatalogoDerivadoCache derivados;
    private final PoliticaStock politicaStock;

    public ComparadorController(ScraperService service, ar.scraper.catalog.PreciosExternosPort preciosExternos,
                                CatalogoDerivadoCache derivados) {
        this(service, preciosExternos, derivados, PoliticaStock.porDefecto());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ComparadorController(ScraperService service, ar.scraper.catalog.PreciosExternosPort preciosExternos,
                                CatalogoDerivadoCache derivados, PoliticaStock politicaStock) {
        this.service = service;
        this.preciosExternos = preciosExternos;
        this.derivados = derivados;
        this.politicaStock = politicaStock;
    }

    private String safe(String s) { return ProductJson.safe(s); }

    private static boolean esAdmin(org.springframework.security.core.Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    void persistirPreciosExternos(boolean admin, String url, String sitio,
            java.util.List<java.util.Map<String, Object>> persistir, boolean hayResultados) {
        if (admin && hayResultados && StringUtils.isNotBlank(url)) {
            preciosExternos.guardarPreciosExternos(url, sitio, persistir);
        }
    }

    public ResponseEntity<ApiResponse<List<ComparadorDtos.Grupo>>> grupos(String q, String sitio, String categoria,
            String rubro, int minSitios, int page, int size) {
        return grupos(q, sitio, categoria, rubro, minSitios, page, size, null);
    }

    public ResponseEntity<ApiResponse<List<ComparadorDtos.Grupo>>> grupos(String q, String sitio, String categoria,
            String rubro, int minSitios, int page, int size, String stock) {
        return grupos(q, sitio, categoria, rubro, minSitios, page, size, stock, null);
    }

    @GetMapping("/grupos")
    public ResponseEntity<ApiResponse<List<ComparadorDtos.Grupo>>> grupos(@RequestParam(required = false) String q,
            @RequestParam(required = false) String sitio,
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) String rubro,
            @RequestParam(defaultValue = "2") int minSitios,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String stock,
            @RequestParam(required = false) String segmento) {
        if (service.getLastResult() == null) return ResponseEntity.noContent().build();

        var grupos = derivados.grupos(GruposKey.de(service.snapshotVersion(), categoria, rubro, minSitios >= 2));

        var busqueda = BusquedaPorPalabras.de(q);
        if (!busqueda.estaVacia()) {
            grupos = grupos.stream().filter(g -> g.getProductos().stream().anyMatch(busqueda)).toList();
        }

        int sitiosMinimos = minSitios >= 2 ? 2 : 1;
        if (excluirSinStock(stock)) {
            grupos = restringir(grupos, miembros -> politicaStock.candidatos(miembros, false), sitiosMinimos);
        }

        String slug = SegmentoRef.normalizar(segmento);
        if (slug != null) {
            grupos = restringir(grupos, miembros -> miembros.stream()
                    .filter(p -> p.segmento() != null && p.segmento().contiene(slug)).toList(), sitiosMinimos);
        }

        if (StringUtils.isNotBlank(sitio)) {
            grupos = grupos.stream()
                .filter(g -> g.getProductos().stream()
                    .anyMatch(p -> p.sitio() != null && p.sitio().equalsIgnoreCase(sitio)))
                .collect(java.util.stream.Collectors.toList());
        }

        int total     = grupos.size();
        int fromIdx   = Math.min(page * size, total);
        int toIdx     = Math.min(fromIdx + size, total);
        var paginated = grupos.subList(fromIdx, toIdx);

        List<ComparadorDtos.Grupo> items = new ArrayList<>();
        for (var grupo : paginated) {
            List<ComparadorDtos.Precio> precios = new ArrayList<>();
            for (var p : grupo.getProductos()) {
                precios.add(new ComparadorDtos.Precio(safe(p.sitio()), p.precio(), safe(p.url()),
                        safe(p.imagenUrl()), p.precioOriginal(),
                        p.ml() != null && !p.ml().badge().isBlank() ? p.ml().badge() : null,
                        politicaStock.estado(p).wire(), ProductJson.iso(p.vistoEnStockAt()),
                        ProductJson.iso(p.stockChequeadoAt()), ComparadorDtos.SegmentoCompacto.de(p.segmento())));
            }
            items.add(new ComparadorDtos.Grupo(grupo.getNombre(), grupo.getCategoria(), grupo.getImg(),
                    grupo.sitiosDistintos(), grupo.precioMinimo(), grupo.precioMaximo(),
                    Math.round(grupo.ahorroPct() * 10.0) / 10.0, precios, segmentoComun(grupo)));
        }
        return ResponseEntity.ok(ApiResponse.page(items, PageMeta.of(page, size, total)));
    }

    private static ComparadorDtos.SegmentoCompacto segmentoComun(ProductGroup grupo) {
        return SegmentoRef.ancestroComun(grupo.getProductos().stream().map(Product::segmento).toList())
                .map(ComparadorDtos.SegmentoCompacto::de).orElse(null);
    }

    private static List<ProductGroup> restringir(List<ProductGroup> grupos,
            UnaryOperator<List<Product>> filtroDeMiembros, int sitiosMinimos) {
        return grupos.stream()
                .map(g -> filtroDeMiembros.apply(g.getProductos()))
                .filter(miembros -> !miembros.isEmpty())
                .map(ProductGroup::new)
                .filter(g -> g.sitiosDistintos() >= sitiosMinimos)
                .collect(java.util.stream.Collectors.toList());
    }

    private static boolean excluirSinStock(String stock) {
        if (StringUtils.isBlank(stock)) return false;
        return switch (stock.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "todos" -> false;
            case "excluir_sin_stock" -> true;
            default -> throw new ar.scraper.api.ApiException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "solicitud_invalida", "stock desconocido: " + stock.trim() + ". Válidos: todos, excluir_sin_stock");
        };
    }

    @GetMapping("/buscar-externo")
    public ResponseEntity<ApiResponse<ComparadorDtos.BusquedaExterna>> buscarExterno(@RequestParam String q,
            @RequestParam(required = false) String url,
            @RequestParam(defaultValue = "mercadolibre") String sitio,
            org.springframework.security.core.Authentication auth) {
        try {
            String cleanQ = limpiarQueryBusqueda(q);
            LOG.info("[API] buscarExterno q='{}' → limpia='{}'", LogSafe.of(q), LogSafe.of(cleanQ));

            var results  = new ArrayList<ComparadorDtos.ResultadoExterno>();
            var persistir = new ArrayList<java.util.Map<String, Object>>();

            String mlSlug = SLUG_ESPACIOS.matcher(
                    SLUG_NO_PERMITIDO.matcher(
                            ar.scraper.aggregator.text.AccentStripper.strip(cleanQ.toLowerCase()))
                        .replaceAll("").trim())
                .replaceAll("-");
            String searchUrl = "https://listado.mercadolibre.com.ar/" + mlSlug;

            if ("mercadolibre".equals(sitio)) {
                String enc = java.net.URLEncoder.encode(cleanQ, java.nio.charset.StandardCharsets.UTF_8);
                var req = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create(
                        "https://api.mercadolibre.com/sites/MLA/search?q=" + enc + "&limit=8"))
                    .header("Accept","application/json").GET().build();
                var resp = HTTP.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    var root = MAPPER.readTree(resp.body()).path("results");
                    if (root.isArray()) for (var item : root) {
                        double precio = item.path("price").asDouble(0);
                        if (precio <= 0) continue;
                        var row = new ComparadorDtos.ResultadoExterno(
                                item.path("title").asText(""), precio,
                                item.path("permalink").asText(""),
                                item.path("thumbnail").asText(""),
                                item.path("condition").asText("new"),
                                "mercadolibre", java.time.LocalDate.now().toString());
                        results.add(row);
                        var m = new java.util.LinkedHashMap<String, Object>();
                        m.put("titulo",    row.getTitulo());
                        m.put("precio",    row.getPrecio());
                        m.put("url",       row.getUrl());
                        m.put("thumbnail", row.getThumbnail());
                        m.put("condicion", row.getCondicion());
                        m.put("sitio",     row.getSitio());
                        m.put("fecha",     row.getFecha());
                        persistir.add(m);
                    }
                }
            }
            persistirPreciosExternos(esAdmin(auth), url, sitio, persistir, !results.isEmpty());
            return ResponseEntity.ok(ApiResponse.ok(
                    new ComparadorDtos.BusquedaExterna(searchUrl, cleanQ, results)));
        } catch (Exception e) {
            LOG.warn("[API] buscarExterno error: {}", e.getMessage());
            return ResponseEntity.ok(ApiResponse.ok(new ComparadorDtos.BusquedaExterna(
                    "https://www.mercadolibre.com.ar/search?q="
                            + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8),
                    q, List.of())));
        }
    }

    private static final int FLAGS_LIMPIEZA =
        java.util.regex.Pattern.CASE_INSENSITIVE
        | java.util.regex.Pattern.UNICODE_CASE
        | java.util.regex.Pattern.UNICODE_CHARACTER_CLASS;

    private static final java.util.regex.Pattern Q_TALLE_ETIQUETADO =
        java.util.regex.Pattern.compile("\\b(talle|talla|size)[:\\s]*\\S+", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_TALLE_SUELTO =
        java.util.regex.Pattern.compile("\\b(xs|xxs|s|m|l|xl|xxl|xxxl|3xl)\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_NUMERO_CORTO =
        java.util.regex.Pattern.compile("\\b\\d{1,2}([,.]5)?\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_COLOR =
        java.util.regex.Pattern.compile("\\b(negro|negra|blanco|blanca|azul|rojo|roja|verde|gris|beige"
            + "|naranja|amarillo|violeta|marron|celeste|rosa|plateado|dorado"
            + "|tostado|crudo|ivory|navy|khaki|oliva|militar)\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_GENERO =
        java.util.regex.Pattern.compile("\\b(de hombre|de mujer|para hombre|para mujer"
            + "|masculino|femenino|unisex|hombre|mujer)\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_DESCRIPTOR =
        java.util.regex.Pattern.compile("\\b(original|importado|nuevo|nueva|edicion"
            + "|coleccion|temporada|primavera|verano|invierno|fw|ss)\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_SKU_LARGO =
        java.util.regex.Pattern.compile("\\b\\d{5,}\\b", FLAGS_LIMPIEZA);
    private static final java.util.regex.Pattern Q_PUNTUACION =
        java.util.regex.Pattern.compile("[,/|()\\[\\]]+");
    private static final java.util.regex.Pattern Q_ESPACIOS =
        java.util.regex.Pattern.compile("\\s{2,}");

    private String limpiarQueryBusqueda(String nombre) {
        if (StringUtils.isBlank(nombre)) return "";
        String q = nombre;

        q = Q_TALLE_ETIQUETADO.matcher(q).replaceAll("");
        q = Q_TALLE_SUELTO.matcher(q).replaceAll("");
        q = Q_NUMERO_CORTO.matcher(q).replaceAll("");

        q = Q_COLOR.matcher(q).replaceAll("");

        q = Q_GENERO.matcher(q).replaceAll("");

        q = Q_DESCRIPTOR.matcher(q).replaceAll("");

        q = Q_SKU_LARGO.matcher(q).replaceAll("");

        q = Q_PUNTUACION.matcher(q).replaceAll(" ");
        q = Q_ESPACIOS.matcher(q).replaceAll(" ").trim();

        if (q.length() > 60) {
            int cut = q.lastIndexOf(' ', 60);
            q = (cut > 15 ? q.substring(0, cut) : q.substring(0, 60)).trim();
        }
        return q.isBlank() ? nombre.substring(0, Math.min(40, nombre.length())) : q;
    }
}

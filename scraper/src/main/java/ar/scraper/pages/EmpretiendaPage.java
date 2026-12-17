package ar.scraper.pages;

import ar.scraper.model.Product;
import ar.scraper.model.SitioCategoriaNodo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Page;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class EmpretiendaPage extends StorePage implements CatalogPage, ArbolDeCategorias {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int POR_PAGINA = 12;
    private static final int MAX_PAGINAS = 60;
    private static final String CONFIGURACION_JS = """
            () => JSON.stringify({
              categorias: window.categorias_flatten || [],
              cdn: window.cdn_products || ''
            })
            """;
    private static final String FETCH_JSON = """
            (pagina) => fetch('/v4/product?filter_page=' + pagina + '&filter_order=0', {
              headers: {
                'Accept': 'application/json',
                'X-Requested-With': 'XMLHttpRequest',
                'X-CSRF-TOKEN': document.querySelector('meta[name="csrf-token"]').content
              }
            }).then(async response => {
              const body = await response.text();
              if (!response.ok) throw new Error('HTTP ' + response.status + ': ' + body.slice(0, 120));
              return body;
            })
            """;

    record Categoria(String nombre, String path, Integer padre) {}
    record Configuracion(Map<Integer, Categoria> categorias, String cdn) {}
    record Listado(List<Product> productos, int crudos, List<String> sinCategoria) {}
    private record Oferta(double precio, Double original) {}

    private Map<Integer, Categoria> categorias = Map.of();

    public EmpretiendaPage(Page page, int timeoutMs, String sitio, String baseUrl,
                           double precioMin, double precioMax) {
        super(page, timeoutMs, sitio, baseUrl, precioMin, precioMax);
    }

    @Override
    public List<Product> scrapeAll() {
        navegarExigiendoOk(baseUrl, 1);
        Configuracion config = parseConfiguracion((String) page.evaluate(CONFIGURACION_JS));
        categorias = config.categorias();
        List<Product> result = recorrer(config);
        if (result.isEmpty()) throw new EmpretiendaPayloadException("el catálogo no dejó ningún producto utilizable");
        return result;
    }

    @Override
    public List<SitioCategoriaNodo> arbolDeCategorias() {
        return categorias.entrySet().stream()
                .map(e -> new SitioCategoriaNodo(e.getKey(), e.getValue().padre(), e.getValue().nombre(), false))
                .toList();
    }

    private List<Product> recorrer(Configuracion config) {
        List<Product> result = new ArrayList<>();
        Set<String> vistas = new HashSet<>();

        for (int pagina = 0; pagina < MAX_PAGINAS; pagina++) {
            Listado listado;
            try {
                String json = (String) page.evaluate(FETCH_JSON, pagina);
                listado = parseListado(json, sitio, dominioPublico(baseUrl), config, precioMin, precioMax);
            } catch (RuntimeException e) {
                if (result.isEmpty()) throw e;
                registrarTruncamiento(pagina + 1, e);
                return result;
            }
            if (listado.crudos() == 0) return result;
            if (!listado.sinCategoria().isEmpty()) {
                log.warn("[{}] Empretienda p{}: {} productos salteados por categoría desconocida: {}",
                        sitio, pagina, listado.sinCategoria().size(), listado.sinCategoria());
            }
            int anteriores = result.size();
            listado.productos().stream().filter(p -> vistas.add(p.url())).forEach(result::add);
            log.debug("[{}] Empretienda p{}: {} crudos, {} acumulados", sitio, pagina, listado.crudos(), result.size());
            if (!listado.productos().isEmpty() && result.size() == anteriores) {
                registrarTruncamiento(pagina + 1,
                        new EmpretiendaPayloadException("página repetida: no aporta productos nuevos"));
                return result;
            }
            if (listado.crudos() < POR_PAGINA) return result;
        }
        registrarTruncamiento(MAX_PAGINAS,
                new EmpretiendaPayloadException("límite de " + MAX_PAGINAS + " páginas alcanzado"));
        return result;
    }

    static Configuracion parseConfiguracion(String json) {
        try {
            JsonNode root = MAPPER.readTree(StringUtils.defaultString(json));
            String cdn = root.path("cdn").asText("").trim();
            JsonNode categorias = root.path("categorias");
            Map<Integer, Categoria> result = new LinkedHashMap<>();
            if (categorias.isArray()) {
                for (JsonNode n : categorias) {
                    if (!n.path("idCategorias").isInt()) continue;
                    String nombre = n.path("c_nombre").asText("").trim();
                    String path = n.path("c_link_full").asText("").trim();
                    Integer padre = n.path("c_padre").isInt() ? n.path("c_padre").asInt() : null;
                    if (!nombre.isEmpty() && path.startsWith("/")) {
                        result.put(n.path("idCategorias").asInt(), new Categoria(nombre, path, padre));
                    }
                }
            }
            if (cdn.isEmpty() || result.isEmpty()) {
                throw new EmpretiendaPayloadException("faltan categorias_flatten o cdn_products");
            }
            return new Configuracion(result, cdn.endsWith("/") ? cdn : cdn + "/");
        } catch (JsonProcessingException | NullPointerException e) {
            throw new EmpretiendaPayloadException("configuración inválida: " + prefijo(json));
        }
    }

    static Listado parseListado(String json, String sitio, String dominio, Configuracion config,
                                double precioMin, double precioMax) {
        JsonNode root;
        try {
            root = MAPPER.readTree(StringUtils.defaultString(json));
        } catch (JsonProcessingException e) {
            throw new EmpretiendaPayloadException("respuesta no JSON: " + prefijo(json));
        }
        if (root == null || root.path("status").asInt(-1) != 200 || !root.path("data").isArray()) {
            throw new EmpretiendaPayloadException("respuesta inesperada: " + prefijo(json));
        }

        JsonNode data = root.path("data");
        List<Product> productos = new ArrayList<>();
        List<String> sinCategoria = new ArrayList<>();
        for (JsonNode n : data) {
            String nombre = n.path("p_nombre").asText("").trim();
            String slug = n.path("p_link").asText("").trim();
            int categoriaId = n.path("Categorias_idCategorias").asInt(-1);
            Categoria categoria = config.categorias().get(categoriaId);
            if (nombre.isEmpty() || slug.isEmpty() || n.path("p_desactivado").asInt(0) == 1) continue;
            if (categoria == null) {
                sinCategoria.add(nombre);
                continue;
            }

            JsonNode fuentePrecio = variantePrecio(n);
            Oferta oferta = oferta(fuentePrecio, fuentePrecio == n ? "p_" : "s_");
            if (oferta.precio() <= 0 || oferta.precio() < precioMin || oferta.precio() > precioMax) continue;

            productos.add(Product.builder()
                    .sitio(sitio)
                    .nombre(nombre)
                    .precio(oferta.precio())
                    .precioOriginal(oferta.original())
                    .url(dominio + categoria.path() + "/" + slug)
                    .imagenUrl(imagen(n.path("imagenes"), config.cdn()))
                    .categoria(categoria.nombre())
                    .genero("")
                    .talles(List.of())
                    .sitioCategoriaOrigenId(categoriaId)
                    .enStock(enStock(n.path("stock")))
                    .build());
        }
        return new Listado(productos, data.size(), sinCategoria);
    }

    private static JsonNode variantePrecio(JsonNode producto) {
        JsonNode stock = producto.path("stock");
        if (!stock.isArray() || stock.isEmpty()) return producto;
        JsonNode elegida = null;
        double mejor = Double.MAX_VALUE;
        for (JsonNode variante : stock) {
            if (!Boolean.TRUE.equals(estadoVariante(variante))) continue;
            double precio = oferta(variante, "s_").precio();
            if (precio > 0 && precio < mejor) {
                mejor = precio;
                elegida = variante;
            }
        }
        return elegida != null ? elegida : stock.get(0);
    }

    private static Oferta oferta(JsonNode n, String prefijo) {
        double regular = n.path(prefijo + "precio").asDouble(0);
        double promocional = n.path(prefijo + "precio_oferta").asDouble(0);
        boolean oferta = n.path(prefijo + "oferta").asInt(0) == 1 && promocional > 0;
        double precio = oferta ? promocional : regular;
        return new Oferta(precio, oferta && regular > precio ? regular : null);
    }

    private static Boolean enStock(JsonNode stock) {
        if (!stock.isArray() || stock.isEmpty()) return null;
        boolean todasAgotadas = true;
        for (JsonNode variante : stock) {
            Boolean estado = estadoVariante(variante);
            if (Boolean.TRUE.equals(estado)) return true;
            if (estado == null) todasAgotadas = false;
        }
        return todasAgotadas ? false : null;
    }

    private static Boolean estadoVariante(JsonNode variante) {
        JsonNode cantidad = variante.path("s_cantidad");
        JsonNode ilimitado = variante.path("s_ilimitado");
        if (ilimitado.isNumber() && ilimitado.asInt() != 0) return true;
        if (cantidad.isNumber() && cantidad.asDouble() > 0) return true;
        return cantidad.isNumber() && ilimitado.isNumber() ? false : null;
    }

    private static String imagen(JsonNode imagenes, String cdn) {
        if (!imagenes.isArray() || imagenes.isEmpty()) return "";
        String link = imagenes.get(0).path("i_link").asText("").trim();
        if (link.startsWith("https://") || link.startsWith("http://")) return link;
        return link.isEmpty() ? "" : cdn + link;
    }

    private static String prefijo(String json) {
        return StringUtils.abbreviate(StringUtils.defaultString(json).replaceAll("\\s+", " "), 160);
    }
}

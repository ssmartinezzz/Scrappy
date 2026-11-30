package ar.scraper.pages;

import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Page;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import org.apache.commons.lang3.StringUtils;

/**
 * Two-level category discovery: top-level slugs from the homepage nav, then LEAF sub-category slugs
 * from each top category's landing page — the landing page itself shows 12 unrepresentative items
 * and is never treated as a yield source, only as a source of leaf links.
 */
public class OsCommercePage extends StorePage implements CatalogPage {

    private static final Logger log = LoggerFactory.getLogger(OsCommercePage.class);
    private static final int MAX_PAGES = 40;

    private static final Set<String> DENYLIST = Set.of(
            "carrito", "mi-cuenta", "checkout", "login", "registro", "contacto", "productos",
            // Venex's menu links a postal-code lookup tool; asking it for a listing is a 404 that marks the site partial.
            "buscador-de-codigos-postales");


    public OsCommercePage(Page page, int timeoutMs, String sitio, String baseUrl,
                           double precioMin, double precioMax) {
        super(page, timeoutMs, sitio, sinBarraFinal(baseUrl), precioMin, precioMax);
    }

    public List<Product> scrapeAll() {
        List<Product> result = new ArrayList<>();
        Set<String> vistasGlobal = new HashSet<>();

        List<String> topSlugs = discoverTopCategorySlugs();
        log.info("[{}] categorías top-level osCommerce: {}", sitio, topSlugs);

        boolean algunaCategoriaRespondio = false;
        for (String topSlug : topSlugs) {
            List<String> leaves;
            try {
                leaves = discoverLeafCategorySlugs(topSlug);
                algunaCategoriaRespondio = true;
            } catch (RespuestaHttpException e) {
                registrarTruncamiento("categoría " + topSlug, e);
                // A refusal before any category has answered is the site blocking us, not one
                // forbidden category: asking the other ones only adds requests to a closed door.
                if (e.status() == 403 && !algunaCategoriaRespondio && result.isEmpty()) break;
                leaves = List.of();
            }
            log.debug("[{}] {} -> {} sub-categorías leaf", sitio, topSlug, leaves.size());
            List<String> targets = resolveCrawlTargets(baseUrl, topSlug, leaves);
            String categoriaHintFallback = humanize(topSlug);
            for (String targetUrl : targets) {
                String categoriaHint = leaves.isEmpty()
                        ? categoriaHintFallback
                        : humanize(targetUrl.substring(targetUrl.lastIndexOf('/') + 1));
                List<Product> productos = crawlLeafCategory(targetUrl, categoriaHint);
                for (Product p : productos) {
                    if (vistasGlobal.add(p.url())) result.add(p);
                }
            }
        }
        log.info("[{}] COMPLETADO: {} productos", sitio, result.size());
        return result;
    }

    List<Product> crawlLeafCategory(String leafUrl, String categoriaHint) {
        List<Product> result = new ArrayList<>();
        crawlPaginas(MAX_PAGES, "leaf=" + leafUrl, p -> urlDePagina(leafUrl, p),
                html -> parseListing(html, sitio, baseUrl, categoriaHint, precioMin, precioMax),
                new HashSet<>(), result, true);
        return result;
    }

    /**
     * The store's largest page size: 12 a page took ~230 listing loads for the whole catalog, and
     * Cloudflare starts challenging Venex after a burst of them (measured 2026-11-30).
     */
    static final int ITEMS_POR_PAGINA = 96;

    static String urlDePagina(String leafUrl, int pagina) {
        return leafUrl + "?limit=" + ITEMS_POR_PAGINA + (pagina > 1 ? "&page=" + pagina : "");
    }

    /**
     * A top category with no discoverable leaves is NOT skipped — measured live (2026-08-13) that
     * flat categories like {@code /notebooks} serve products directly (12 on page 1, same
     * {@code product-box} shape as any leaf) instead of nesting further.
     */
    static List<String> resolveCrawlTargets(String baseUrl, String topSlug, List<String> leafSlugs) {
        String base = baseUrl.replaceAll("/+$", "");
        if (!leafSlugs.isEmpty()) {
            return leafSlugs.stream().map(leaf -> base + "/" + topSlug + "/" + leaf).toList();
        }
        return List.of(base + "/" + topSlug);
    }

    private List<String> discoverTopCategorySlugs() {
        try {
            navegarExigiendoOk(baseUrl + "/", 1);
            List<String> discovered = extractTopCategorySlugs(page.content());
            if (!discovered.isEmpty()) return discovered;
        } catch (Exception e) {
            log.debug("[{}] discover top slugs error: {}", sitio, e.getMessage());
            if (e instanceof RespuestaHttpException) registrarTruncamiento("inicio", e);
        }
        log.warn("[{}] nav discovery returned 0 top-level slugs", sitio);
        return List.of();
    }

    private List<String> discoverLeafCategorySlugs(String topSlug) {
        try {
            navegarExigiendoOk(baseUrl + "/" + topSlug, 1);
            List<String> leaves = extractLeafCategorySlugs(page.content(), topSlug);
            if (!leaves.isEmpty()) return leaves;
        } catch (RespuestaHttpException e) {
            throw e;
        } catch (Exception e) {
            log.debug("[{}] discover leaf slugs error for {}: {}", sitio, topSlug, e.getMessage());
        }
        log.warn("[{}] '{}' no tiene sub-categorías leaf descubribles", sitio, topSlug);
        return List.of();
    }

    private static String humanize(String slug) {
        String[] words = slug.split("-");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isBlank()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    /**
     * Two shapes are possible for the SAME markup and both must match: the raw HTML the server
     * sends over the wire uses {@code onclick='enhancedClick({"id":...})'} (single-quoted
     * attribute, literal double quotes inside the JSON) — but {@code BasePage.navigateTo} +
     * {@code page.content()} return Chromium's RE-SERIALIZED DOM, not the raw response body:
     * attributes get normalized to double quotes and the JSON's inner double quotes become the
     * {@code &quot;} entity — {@code onclick="enhancedClick({&quot;id&quot;:...})"}.
     */
    /**
     * Captures the whole {@code enhancedClick({...})} argument so Jackson can read it, instead of
     * picking fields out with a regex per field.
     */
    private static final java.util.regex.Pattern ENHANCED_CLICK_ARG = java.util.regex.Pattern.compile(
            "enhancedClick\\((\\{.*?\\})\\)");
    private static final java.util.regex.Pattern PRODUCT_URL = java.util.regex.Pattern.compile(
            "<a href=\"([^\"]+)\"\\s+onclick=['\"]enhancedClick");
    private static final java.util.regex.Pattern IMG = java.util.regex.Pattern.compile("<img src=\"([^\"]+)\"");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Venex parks some out-of-stock products at $999.999 instead of their price. In stock, the same
     * figure is a real price (a GPU + PSU combo), so only the pair of both signals is dropped.
     */
    private static final double PRECIO_PLACEHOLDER = 999_999;
    private static final String SIN_STOCK = "label-no-stock";

    private static String normalizeQuotedEntities(String html) {
        return html.replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'");
    }

    static List<Product> parseListing(String html, String sitio, String baseUrl,
                                       String categoriaHint, double precioMin, double precioMax) {
        if (StringUtils.isBlank(html)) return List.of();
        html = normalizeQuotedEntities(html);

        List<Product> result = new ArrayList<>();
        Set<String> vistasEnPagina = new HashSet<>();
        for (String card : cards(html, "<div class=\"product-box\"")) {
            var mUrl = PRODUCT_URL.matcher(card);
            if (!mUrl.find()) continue;
            String url = mUrl.group(1);

            var mClick = ENHANCED_CLICK_ARG.matcher(card);
            if (!mClick.find()) continue;
            JsonNode click;
            try {
                click = MAPPER.readTree(mClick.group(1));
            } catch (Exception e) {
                continue;
            }
            if (!click.isObject()) continue;

            String nombre = click.path("name").asText("").trim();
            String categoriaJson = click.path("category").asText("").trim();
            if (nombre.isBlank() || url.isBlank() || !vistasEnPagina.add(url)) continue;

            double precio;
            try {
                precio = Double.parseDouble(click.path("price").asText(""));
            } catch (NumberFormatException e) {
                continue;
            }
            if (precio <= 0 || precio < precioMin || precio > precioMax) continue;
            if (precio == PRECIO_PLACEHOLDER && card.contains(SIN_STOCK)) continue;

            String img = ImageUrl.primera(IMG, card, baseUrl);

            String categoria = !categoriaJson.isBlank() ? categoriaJson : categoriaHint;

            // The label is the only stock signal in the listing; its absence is not proof of stock.
            Boolean enStock = card.contains(SIN_STOCK) ? Boolean.FALSE : null;
            result.add(tecnologia(sitio, nombre, precio, null, url, img, categoria, enStock));
        }
        return result;
    }

    private static final java.util.regex.Pattern TOP_NAV_LINK = java.util.regex.Pattern.compile(
            "href=\"https?://[^\"/]+/([a-z0-9][a-z0-9-]*)/?\"");

    static List<String> extractTopCategorySlugs(String navHtml) {
        if (StringUtils.isBlank(navHtml)) return List.of();
        Set<String> slugs = new LinkedHashSet<>();
        var m = TOP_NAV_LINK.matcher(navHtml);
        while (m.find()) {
            String slug = m.group(1);
            if (!DENYLIST.contains(slug)) slugs.add(slug);
        }
        return List.copyOf(slugs);
    }

    static List<String> extractLeafCategorySlugs(String landingHtml, String topSlug) {
        if (StringUtils.isBlank(landingHtml)) return List.of();
        var pattern = java.util.regex.Pattern.compile(
                "href=\"https?://[^\"/]+/" + java.util.regex.Pattern.quote(topSlug)
                        + "/([a-z0-9][a-z0-9-]*)/?\"");
        Set<String> leaves = new LinkedHashSet<>();
        var m = pattern.matcher(landingHtml);
        while (m.find()) leaves.add(m.group(1));
        return List.copyOf(leaves);
    }
}

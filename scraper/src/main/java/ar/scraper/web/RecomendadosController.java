package ar.scraper.web;

import ar.scraper.catalog.PoliticaStock;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.model.Product;
import ar.scraper.json.ProductJson;
import ar.scraper.favoritos.FavoritosPort;
import ar.scraper.security.Sujeto;
import ar.scraper.catalog.CatalogoActualizado;
import ar.scraper.outfits.BaseTendenciaProvider;
import ar.scraper.outfits.CandidateSources;
import ar.scraper.outfits.CatalogoLru;
import ar.scraper.outfits.FeedCache;
import ar.scraper.outfits.FeedReranker;
import ar.scraper.outfits.FeedbackModels;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.OutfitService;
import ar.scraper.outfits.RecommendationService;
import ar.scraper.outfits.TasteProfile;
import ar.scraper.outfits.TextSimilarityIndex;
import ar.scraper.outfits.TextSimilarityIndexProvider;
import ar.scraper.api.ApiException;
import ar.scraper.api.ApiResponse;
import ar.scraper.api.PageMeta;
import ar.scraper.web.dto.EventosRecomendadosRequest;
import ar.scraper.web.dto.OpResult;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

@RestController
@RequestMapping("/api")
public class RecomendadosController {

    static final int EVENTOS_PERFIL = 500;
    static final int CAPACIDAD_BASES = 64;
    private static final Set<String> EVENTOS_QUE_INVALIDAN = Set.of("like", "dislike", "favorito", "ver");

    private record ClaveBase(int catalogo, String categoria, String genero) {}

    private record Peticion(UUID sujeto, Instant ahora, int pagina, int tamanio, String genero, String categoria) {}

    public record Dependencias(Clock reloj, ImageEmbeddingIndexProvider indices, TextSimilarityIndexProvider textos,
                               FeedCache cache, BaseTendenciaProvider precalculo) {
        public Dependencias(Clock reloj, ImageEmbeddingIndexProvider indices, TextSimilarityIndexProvider textos,
                            FeedCache cache) {
            this(reloj, indices, textos, cache,
                    cache.habilitada() ? new BaseTendenciaProvider() : BaseTendenciaProvider.deshabilitado());
        }
    }

    private final ScraperService service;
    private final ar.scraper.feedback.FeedbackPort feedback;
    private final RecommendationService recommendationService;
    private final ar.scraper.security.ActorResolver actorResolver;
    private final PoliticaStock politicaStock;
    private final Clock reloj;
    private final ImageEmbeddingIndexProvider indices;
    private final FeedReranker reranker;
    private final TextSimilarityIndexProvider textos;
    private final FeedCache cache;
    private final BaseTendenciaProvider precalculo;
    private final CatalogoLru<ClaveBase, CandidateSources.BaseTendencia> bases;
    private final FavoritosPort favoritos;

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver) {
        this(service, feedback, recommendationService, actorResolver, PoliticaStock.porDefecto());
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock) {
        this(service, feedback, recommendationService, actorResolver, politicaStock, Clock.systemUTC());
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  ImageEmbeddingIndexProvider indices) {
        this(service, feedback, recommendationService, actorResolver, politicaStock, Clock.systemUTC(), indices);
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  ImageEmbeddingIndexProvider indices, TextSimilarityIndexProvider textos,
                                  FeedCache feedCache) {
        this(service, feedback, recommendationService, actorResolver, politicaStock,
                new Dependencias(Clock.systemUTC(), indices, textos, feedCache));
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  ImageEmbeddingIndexProvider indices, TextSimilarityIndexProvider textos,
                                  FeedCache feedCache,
                                  org.springframework.beans.factory.ObjectProvider<FavoritosPort> favoritos) {
        this(service, feedback, recommendationService, actorResolver, politicaStock,
                new Dependencias(Clock.systemUTC(), indices, textos, feedCache), favoritos.getIfAvailable());
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  Clock reloj) {
        this(service, feedback, recommendationService, actorResolver, politicaStock, reloj,
                ImageEmbeddingIndexProvider.vacio());
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  Clock reloj, ImageEmbeddingIndexProvider indices) {
        this(service, feedback, recommendationService, actorResolver, politicaStock,
                new Dependencias(reloj, indices, TextSimilarityIndexProvider.vacio(), FeedCache.deshabilitada()));
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  Dependencias dependencias) {
        this(service, feedback, recommendationService, actorResolver, politicaStock, dependencias, null);
    }

    public RecomendadosController(ScraperService service, ar.scraper.feedback.FeedbackPort feedback,
                                  RecommendationService recommendationService,
                                  ar.scraper.security.ActorResolver actorResolver, PoliticaStock politicaStock,
                                  Dependencias dependencias, FavoritosPort favoritos) {
        this.favoritos = favoritos;
        this.service = service;
        this.feedback = feedback;
        this.recommendationService = recommendationService;
        this.actorResolver = actorResolver;
        this.politicaStock = politicaStock;
        this.reloj = dependencias.reloj();
        this.indices = dependencias.indices();
        this.reranker = new FeedReranker(recommendationService);
        this.textos = dependencias.textos();
        this.cache = dependencias.cache();
        this.precalculo = dependencias.precalculo();
        this.bases = new CatalogoLru<>(cache.habilitada() ? CAPACIDAD_BASES : 0);
    }

    private List<Product> broadenGenero(List<Product> base, String generoSolicitado) {
        Map<String, List<Product>> byCategoria = base.stream()
                .collect(Collectors.groupingBy(
                        p -> p.categoria() == null ? "" : p.categoria(),
                        LinkedHashMap::new, Collectors.toList()));

        List<Product> result = new ArrayList<>();
        for (Map.Entry<String, List<Product>> entry : byCategoria.entrySet()) {
            List<Product> productosCategoria = entry.getValue();

            List<Product> step1 = productosCategoria.stream()
                    .filter(p -> generoBridgeMatch(p, generoSolicitado))
                    .collect(Collectors.toList());
            if (!step1.isEmpty()) {
                result.addAll(step1);
                continue;
            }

            List<Product> step2 = productosCategoria.stream()
                    .filter(p -> "unisex".equalsIgnoreCase(p.genero() != null ? p.genero().trim() : ""))
                    .collect(Collectors.toList());
            if (!step2.isEmpty()) {
                result.addAll(step2);
                continue;
            }

            result.addAll(productosCategoria);
        }
        return result;
    }

    private static boolean generoMantieneTodos(String generoSolicitado) {
        return StringUtils.isBlank(generoSolicitado) || "unisex".equalsIgnoreCase(generoSolicitado);
    }

    private boolean generoBridgeMatch(Product p, String generoSolicitado) {
        String g = p.genero() != null ? p.genero().trim() : "";
        if (g.isEmpty()) return true;
        if ("unisex".equalsIgnoreCase(g)) return true;
        if (generoMantieneTodos(generoSolicitado)) return true;
        return g.equalsIgnoreCase(generoSolicitado);
    }

    @GetMapping("/recomendados")
    public ResponseEntity<ApiResponse<List<ObjectNode>>> recomendados(@RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "24") int size,
            @RequestParam(required = false)    String genero,
            @RequestParam(required = false)    String categoria) {
        AggregatedResult r = service.getLastResult();
        if (r == null) return ResponseEntity.ok(ApiResponse.page(List.of(), PageMeta.of(Math.max(0, page), Math.max(1, size), 0)));

        UUID sujeto = Sujeto.de(actorResolver);
        int paginaPedida = Math.max(0, page);
        int tamanio      = Math.max(1, size);
        Instant ahora = reloj.instant();
        TextSimilarityIndex texto = textos.actual(r.productos());
        precalculo.precalentada(r.productos(), this::baseSinFiltros);
        FeedCache.Clave clave = new FeedCache.Clave(sujeto, LocalDate.ofInstant(ahora, ZoneOffset.UTC).toEpochDay(),
                System.identityHashCode(r), System.identityHashCode(texto), normalizarCategoria(categoria),
                normalizarGenero(genero));

        FeedCache.Entrada entrada = cache.buscar(clave, r);
        if (entrada == null || entrada.profundidad() < limiteDe(entrada.universo(), paginaPedida, tamanio)) {
            entrada = calcular(r, new Peticion(sujeto, ahora, paginaPedida, tamanio, genero, categoria), texto,
                    clave);
        }
        return respuesta(entrada, paginaPedida, tamanio);
    }

    private FeedCache.Entrada calcular(AggregatedResult r, Peticion peticion, TextSimilarityIndex texto,
                                       FeedCache.Clave clave) {
        long marca = cache.marca();
        UUID sujeto = peticion.sujeto();
        String categoria = peticion.categoria();
        String genero = peticion.genero();
        var feedbackRows = feedback.obtenerOutfitFeedback(sujeto);
        var dismissCats  = feedback.obtenerCategoriaDismiss(sujeto);
        List<TasteProfile.Favorito> favoritosActuales = favoritosDe(sujeto);
        var modelo = conFavoritosExcluidos(FeedbackModels.buildPorUrl(feedbackRows, dismissCats), favoritosActuales);
        var perfil = TasteProfile.construir(feedback.obtenerRecomendacionEventos(sujeto, EVENTOS_PERFIL),
                favoritosActuales, r.productos(), peticion.ahora(), indices.actual());

        List<Product> candidatos = r.productos();
        if (StringUtils.isNotBlank(categoria)) {
            String c = categoria;
            candidatos = candidatos.stream()
                    .filter(p -> c.equalsIgnoreCase(p.categoria()))
                    .collect(Collectors.toList());
        }
        boolean mantieneTodos = generoMantieneTodos(genero);
        if (!mantieneTodos) candidatos = broadenGenero(candidatos, genero);

        int limite = limiteDe(candidatos.size(), peticion.pagina(), peticion.tamanio());
        int profundidad = cache.habilitada()
                ? FeedReranker.limite(0, Math.max(limite, FeedCache.PROFUNDIDAD), candidatos.size())
                : limite;

        var solicitud = new FeedReranker.Solicitud(candidatos, r.productos(), modelo, perfil, sujeto,
                peticion.ahora(), StringUtils.isBlank(categoria), mantieneTodos);
        var adicionales = new FeedReranker.Adicionales(texto, baseDe(r, clave, candidatos, mantieneTodos));
        var entrada = new FeedCache.Entrada(reranker.rankear(solicitud, adicionales, profundidad), candidatos.size(),
                profundidad);
        if (cache.habilitada()) cache.guardar(clave, r, entrada, marca);
        return entrada;
    }

    private List<TasteProfile.Favorito> favoritosDe(UUID sujeto) {
        if (favoritos == null) return List.of();
        List<TasteProfile.Favorito> lista = new ArrayList<>();
        for (Map<String, String> f : favoritos.listarFavoritos(sujeto)) {
            String url = f.get("url");
            if (StringUtils.isBlank(url)) continue;
            lista.add(new TasteProfile.Favorito(url, instanteDe(f.get("added_at"))));
        }
        return lista;
    }

    private static Instant instanteDe(String texto) {
        if (StringUtils.isBlank(texto)) return null;
        try {
            return Instant.parse(texto.trim());
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    private static OutfitService.FeedbackModel conFavoritosExcluidos(OutfitService.FeedbackModel modelo,
                                                                    List<TasteProfile.Favorito> favoritos) {
        if (favoritos.isEmpty()) return modelo;
        Set<String> exclude = new java.util.HashSet<>(modelo.exclude());
        for (TasteProfile.Favorito f : favoritos) exclude.add(f.url());
        return new OutfitService.FeedbackModel(exclude, modelo.boostLikeCount(), modelo.excludeCategoria());
    }

    private CandidateSources.BaseTendencia baseDe(AggregatedResult r, FeedCache.Clave clave,
                                                  List<Product> candidatos, boolean mantieneTodos) {
        if (!bases.habilitado()) return null;
        if (clave.categoria().isEmpty() && clave.genero().isEmpty()) {
            CandidateSources.BaseTendencia lista = precalculo.precalentada(r.productos(), this::baseSinFiltros);
            if (lista != null) return lista;
        }
        var claveBase = new ClaveBase(clave.catalogo(), clave.categoria(), clave.genero());
        CandidateSources.BaseTendencia base = bases.buscar(claveBase, r);
        if (base == null) {
            base = reranker.baseTendencia(candidatos, mantieneTodos);
            bases.guardar(claveBase, r, base);
        }
        return base;
    }

    @EventListener
    void alActualizarseElCatalogo(CatalogoActualizado evento) {
        AggregatedResult r = service.getLastResult();
        if (r == null) return;
        textos.actual(r.productos());
        precalculo.precalentada(r.productos(), this::baseSinFiltros);
    }

    private CandidateSources.BaseTendencia baseSinFiltros(List<Product> productos) {
        return reranker.baseTendencia(productos, true);
    }

    private ResponseEntity<ApiResponse<List<ObjectNode>>> respuesta(FeedCache.Entrada entrada, int paginaPedida,
                                                                    int tamanio) {
        int universo = entrada.universo();
        int desde = desdeDe(universo, paginaPedida, tamanio);
        RecommendationService.PaginaRankeada ranked = FeedReranker.recortar(entrada.ranking(), desde,
                limiteDe(universo, paginaPedida, tamanio));
        List<ObjectNode> items = new ArrayList<>();
        for (Product p : ranked.productos()) {
            ObjectNode n = JsonNodeFactory.instance.objectNode();
            n.put("url", StringUtils.defaultString(p.url()));
            ProductJson.escribir(n, p, politicaStock);
            items.add(n);
        }
        return ResponseEntity.ok(ApiResponse.page(items, PageMeta.of(paginaPedida, tamanio, ranked.total())));
    }

    private static int desdeDe(int universo, int paginaPedida, int tamanio) {
        return (int) Math.min((long) paginaPedida * tamanio, universo);
    }

    private static int limiteDe(int universo, int paginaPedida, int tamanio) {
        return FeedReranker.limite(desdeDe(universo, paginaPedida, tamanio), tamanio, universo);
    }

    private static String normalizarGenero(String genero) {
        return generoMantieneTodos(genero) ? "" : StringUtils.lowerCase(genero, Locale.ROOT);
    }

    private static String normalizarCategoria(String categoria) {
        return StringUtils.isBlank(categoria) ? "" : StringUtils.lowerCase(categoria, Locale.ROOT);
    }

    @PostMapping("/recomendados/feedback")
    public ResponseEntity<ApiResponse<OpResult>> recomendadosFeedback(@RequestBody Map<String, Object> body) {
        String genero = String.valueOf(body.getOrDefault("genero", ""));

        Object itemsObj = body.get("items");
        if (itemsObj instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Map<?, ?> m) {
                    Object url   = m.get("url");
                    Object liked = m.get("liked");
                    if (url == null || liked == null) continue;
                    boolean likedBool = Boolean.parseBoolean(String.valueOf(liked));
                    feedback.guardarOutfitFeedbackItem(Sujeto.de(actorResolver), genero, "catalog",
                            String.valueOf(url), likedBool, "catalog");
                }
            }
        }
        cache.invalidar(Sujeto.de(actorResolver));

        return ResponseEntity.ok(ApiResponse.ok(OpResult.ok()));
    }

    @PostMapping("/recomendados/eventos")
    public ResponseEntity<ApiResponse<OpResult>> recomendadosEventos(@RequestBody EventosRecomendadosRequest body) {
        var eventos = body.validar();
        UUID sujeto = Sujeto.de(actorResolver);
        feedback.guardarRecomendacionEventos(sujeto, eventos);
        if (eventos.stream().anyMatch(e -> EVENTOS_QUE_INVALIDAN.contains(e.tipo()))) cache.invalidar(sujeto);
        return ResponseEntity.ok(ApiResponse.ok(OpResult.ok()));
    }

    @PostMapping("/recomendados/dismiss-categoria")
    public ResponseEntity<ApiResponse<OpResult>> dismissCategoria(@RequestBody Map<String, String> body) {
        String categoria = body.getOrDefault("categoria", "").trim();
        if (categoria.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "solicitud_invalida", "categoria es obligatoria");
        }
        UUID sujeto = Sujeto.de(actorResolver);
        feedback.guardarCategoriaDismiss(sujeto, categoria);
        cache.invalidar(sujeto);
        return ResponseEntity.ok(ApiResponse.ok(OpResult.ok()));
    }

    @DeleteMapping("/recomendados/dismiss-categoria")
    public ResponseEntity<ApiResponse<OpResult>> undismissCategoria(@RequestParam String categoria) {
        UUID sujeto = Sujeto.de(actorResolver);
        feedback.borrarCategoriaDismiss(sujeto, categoria);
        cache.invalidar(sujeto);
        return ResponseEntity.ok(ApiResponse.ok(OpResult.ok()));
    }
}

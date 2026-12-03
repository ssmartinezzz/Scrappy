package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.api.ApiException;
import ar.scraper.api.ApiResponse;
import ar.scraper.feedback.FeedbackPort;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.OfflineEvaluator;
import ar.scraper.outfits.RecommendationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RecomendadosEvaluacionController {

    static final int K_MINIMO = 1;
    static final int K_MAXIMO = 200;
    static final int EVENTOS_MAXIMOS = 1_000_000;

    private final ScraperService service;
    private final FeedbackPort feedback;
    private final RecommendationService recommendationService;

    private final ImageEmbeddingIndexProvider indices;

    public RecomendadosEvaluacionController(ScraperService service, FeedbackPort feedback,
                                            RecommendationService recommendationService) {
        this(service, feedback, recommendationService, ImageEmbeddingIndexProvider.vacio());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RecomendadosEvaluacionController(ScraperService service, FeedbackPort feedback,
                                            RecommendationService recommendationService,
                                            ImageEmbeddingIndexProvider indices) {
        this.indices = indices;
        this.service = service;
        this.feedback = feedback;
        this.recommendationService = recommendationService;
    }

    @GetMapping("/ml/recomendados/evaluacion")
    public ResponseEntity<ApiResponse<OfflineEvaluator.Resultado>> evaluacion(
            @RequestParam(defaultValue = "24") int k) {
        if (k < K_MINIMO || k > K_MAXIMO) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "solicitud_invalida",
                    "k debe estar entre " + K_MINIMO + " y " + K_MAXIMO);
        }
        AggregatedResult r = service.getLastResult();
        if (r == null) {
            throw new ApiException(HttpStatus.CONFLICT, "catalogo_no_disponible",
                    "No hay catalogo cargado: corre un scrape primero");
        }
        var eventos = feedback.obtenerRecomendacionEventos(EVENTOS_MAXIMOS);
        return ResponseEntity.ok(ApiResponse.ok(
                OfflineEvaluator.evaluar(eventos, r.productos(), k, recommendationService, indices.actual())));
    }
}

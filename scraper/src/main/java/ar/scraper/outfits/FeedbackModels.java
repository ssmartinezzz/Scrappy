package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

public final class FeedbackModels {

    private FeedbackModels() {}

    public static OutfitService.FeedbackModel buildPorUrl(
            List<ar.scraper.feedback.OutfitItemRow> rows, Set<String> dismissCategorias) {
        Set<String> exclude = new HashSet<>();
        for (var row : rows) {
            if (!row.liked() && StringUtils.isNotBlank(row.url())) exclude.add(row.url());
        }
        Set<String> excludeCategoria = dismissCategorias != null
                ? new HashSet<>(dismissCategorias) : new HashSet<>();
        return new OutfitService.FeedbackModel(exclude, Map.of(), excludeCategoria);
    }

    public static OutfitService.FeedbackModel build(
            List<ar.scraper.feedback.OutfitItemRow> rows, List<Product> productos,
            Set<String> dismissCategorias) {
        return build(rows, productos, dismissCategorias, null);
    }

    public static OutfitService.FeedbackModel build(
            List<ar.scraper.feedback.OutfitItemRow> rows, List<Product> productos,
            Set<String> dismissCategorias, Set<String> allowedEstilos) {
        Set<String> urlsConFeedback = new HashSet<>();
        for (var row : rows) {
            if (StringUtils.isNotBlank(row.url())) urlsConFeedback.add(row.url());
        }
        Map<String, Product> porUrl = new HashMap<>();
        if (!urlsConFeedback.isEmpty()) {
            for (Product p : productos) {
                if (urlsConFeedback.contains(p.url())) porUrl.put(p.url(), p);
            }
        }

        Map<String, Integer> boostLikeCount = new HashMap<>();
        Set<String> exclude = new HashSet<>();

        for (var row : rows) {
            if (allowedEstilos != null && !allowedEstilos.contains(row.estilo())) continue;
            if (!row.liked()) continue;
            String url = row.url();
            if (StringUtils.isBlank(url)) continue;
            Product p = porUrl.get(url);
            if (p == null) continue;
            String key = OutfitService.FeedbackModel.keyOf(p);
            boostLikeCount.merge(key, 1, Integer::sum);
        }

        for (var row : rows) {
            if (allowedEstilos != null && !allowedEstilos.contains(row.estilo())) continue;
            if (row.liked()) continue;
            String url = row.url();
            if (StringUtils.isBlank(url)) continue;
            Product p = porUrl.get(url);
            if (p == null) continue;
            exclude.add(OutfitService.FeedbackModel.keyOf(p));
        }

        Set<String> excludeCategoria = dismissCategorias != null
                ? new HashSet<>(dismissCategorias) : new HashSet<>();

        return new OutfitService.FeedbackModel(exclude, boostLikeCount, excludeCategoria);
    }
}

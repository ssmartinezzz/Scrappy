package ar.scraper.ml;

import ar.scraper.catalog.SegmentoStats;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SegmentosStatsJson {

    private SegmentosStatsJson() {
    }

    public static Map<String, SegmentoStats> de(JsonNode segmentosStats) {
        Map<String, SegmentoStats> out = new LinkedHashMap<>();
        if (segmentosStats == null || !segmentosStats.isObject()) return out;
        for (var entry : segmentosStats.properties()) {
            JsonNode v = entry.getValue();
            out.put(entry.getKey(), new SegmentoStats(
                    v.path("n").asInt(0), v.path("mean").asLong(0), v.path("median").asLong(0),
                    v.path("mode").asLong(0), v.path("std").asLong(0), v.path("cv").asDouble(0),
                    v.path("q1").asLong(0), v.path("q3").asLong(0), v.path("iqr").asLong(0),
                    v.path("mad").asLong(0), v.path("fence_low").asLong(0), v.path("fence_high").asLong(0)));
        }
        return out;
    }
}

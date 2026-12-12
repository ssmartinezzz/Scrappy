package ar.scraper.ml;

import ar.scraper.catalog.SegmentoStats;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SegmentosStatsJson — the pipeline's segmentosStats as domain values")
class SegmentosStatsJsonTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String CATEGORIA = "almacenamiento";
    private static final String HOJA = "almacenamiento/nvme/1tb";

    @Test
    @DisplayName("the twelve stats of each slug are read, with zero for what is missing")
    void readsTheTwelveStats() throws Exception {
        Map<String, SegmentoStats> stats = SegmentosStatsJson.de(MAPPER.readTree("""
                {"almacenamiento/nvme/1tb": {"n": 51, "mean": 340000, "median": 339990, "mode": 330000, "std": 40000,
                  "cv": 11.8, "q1": 310000, "q3": 370000, "iqr": 60000, "mad": 25000, "fence_low": 220000, "fence_high": 460000},
                 "almacenamiento": {"n": 12}}
                """));

        assertThat(stats).containsOnlyKeys(HOJA, CATEGORIA);
        assertThat(stats.get(HOJA)).isEqualTo(
                new SegmentoStats(51, 340000, 339990, 330000, 40000, 11.8, 310000, 370000, 60000, 25000, 220000, 460000));
        assertThat(stats.get(CATEGORIA)).isEqualTo(new SegmentoStats(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
    }

    @Test
    @DisplayName("a missing, null or non-object node is no stats")
    void absentIsEmpty() throws Exception {
        assertThat(SegmentosStatsJson.de(null)).isEmpty();
        assertThat(SegmentosStatsJson.de(MAPPER.readTree("{}").path("segmentosStats"))).isEmpty();
        assertThat(SegmentosStatsJson.de(MAPPER.readTree("[1]"))).isEmpty();
    }
}

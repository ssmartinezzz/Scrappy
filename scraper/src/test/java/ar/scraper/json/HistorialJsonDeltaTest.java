package ar.scraper.json;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HistorialJsonDeltaTest {

    private static Map<String, Object> fila(String fecha, double precio) {
        return Map.of("fecha", fecha, "precio", precio);
    }

    @Test
    void deltaIsPercentageFromFirstToLastRoundedToOneDecimal() {
        ObjectNode n = HistorialJson.construir(List.of(fila("d1", 100), fila("d2", 80), fila("d3", 150)));
        assertThat(n.get("deltaPct").asDouble()).isEqualTo(50.0);
        assertThat(n.get("min").asDouble()).isEqualTo(80d);
        assertThat(n.get("max").asDouble()).isEqualTo(150d);
        assertThat(n.get("avg").asDouble()).isEqualTo(110d);
    }

    @Test
    void aZeroFirstPriceGivesAZeroDeltaInsteadOfInfinity() {
        ObjectNode n = HistorialJson.construir(List.of(fila("d1", 0), fila("d2", 100)));
        assertThat(n.get("deltaPct").asDouble()).isZero();
    }

    @Test
    void aSinglePointHasNoSummary() {
        ObjectNode n = HistorialJson.construir(List.of(fila("d1", 100)));
        assertThat(n.get("puntos")).hasSize(1);
        assertThat(n.has("deltaPct")).isFalse();
    }
}

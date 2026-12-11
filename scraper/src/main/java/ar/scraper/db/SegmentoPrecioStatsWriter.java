package ar.scraper.db;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class SegmentoPrecioStatsWriter {

    private static final Logger LOG = LoggerFactory.getLogger(SegmentoPrecioStatsWriter.class);

    private static final String UPSERT =
            "INSERT INTO segmento_precio_stats "
                    + "(segmento_id, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high, updated_at) "
                    + "SELECT s.id, ?,?,?,?,?,?,?,?,?,?,?,?,? FROM segmento s WHERE s.slug = ? "
                    + "ON CONFLICT (segmento_id) DO UPDATE SET "
                    + "n=excluded.n, mean=excluded.mean, median=excluded.median, mode=excluded.mode, std=excluded.std, "
                    + "cv=excluded.cv, q1=excluded.q1, q3=excluded.q3, iqr=excluded.iqr, mad=excluded.mad, "
                    + "fence_low=excluded.fence_low, fence_high=excluded.fence_high, updated_at=excluded.updated_at";

    private static final String PODAR =
            "DELETE FROM segmento_precio_stats t "
                    + "WHERE NOT EXISTS (SELECT 1 FROM segmento s WHERE s.id = t.segmento_id AND s.slug = ANY(?)) "
                    + "AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.ml_segmento_id = t.segmento_id)";

    private SegmentoPrecioStatsWriter() {
    }

    static int guardar(JdbcTemplate jdbc, JsonNode statsPorSlug) {
        if (statsPorSlug == null || !statsPorSlug.isObject() || statsPorSlug.isEmpty()) return 0;
        OffsetDateTime now = Timestamps.now();
        List<Map.Entry<String, JsonNode>> filas = new ArrayList<>(statsPorSlug.properties());
        int[][] escritas = jdbc.batchUpdate(UPSERT, filas, filas.size(), (ps, fila) -> {
            JsonNode v = fila.getValue();
            ps.setInt(1, v.path("n").asInt(0));
            ps.setLong(2, v.path("mean").asLong(0));
            ps.setLong(3, v.path("median").asLong(0));
            ps.setLong(4, v.path("mode").asLong(0));
            ps.setLong(5, v.path("std").asLong(0));
            ps.setDouble(6, v.path("cv").asDouble(0));
            ps.setLong(7, v.path("q1").asLong(0));
            ps.setLong(8, v.path("q3").asLong(0));
            ps.setLong(9, v.path("iqr").asLong(0));
            ps.setLong(10, v.path("mad").asLong(0));
            ps.setLong(11, v.path("fence_low").asLong(0));
            ps.setLong(12, v.path("fence_high").asLong(0));
            ps.setObject(13, now);
            ps.setString(14, fila.getKey());
        });
        int guardadas = 0;
        int indice = 0;
        for (int[] lote : escritas) {
            for (int n : lote) {
                if (n == 0) LOG.warn("[DB] segmento_precio_stats: '{}' no es un segmento, se omite", filas.get(indice).getKey());
                else guardadas++;
                indice++;
            }
        }
        return guardadas;
    }

    static int podar(JdbcTemplate jdbc, JsonNode statsPorSlug) {
        if (statsPorSlug == null || !statsPorSlug.isObject() || statsPorSlug.isEmpty()) return 0;
        List<String> slugs = new ArrayList<>();
        statsPorSlug.fieldNames().forEachRemaining(slugs::add);
        String[] vigentes = slugs.toArray(new String[0]);
        return jdbc.update(PODAR, ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", vigentes)));
    }
}

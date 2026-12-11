package ar.scraper.db;

import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.classification.CategoryGroups;
import ar.scraper.catalog.CategoriaStats;
import ar.scraper.catalog.GrupoStats;
import ar.scraper.catalog.GrupoStatsPort;
import ar.scraper.catalog.SegmentoConStats;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.catalog.SegmentoStatsPort;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Repository
class CategoriaStatsRepository implements CategoriaStatsPort, GrupoStatsPort, SegmentoStatsPort {

    private static final Logger LOG = LoggerFactory.getLogger(CategoriaStatsRepository.class);

    private final JdbcTemplate jdbc;

    CategoriaStatsRepository(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void guardarCategoriaStats(JsonNode statsNode) {
        if (statsNode == null) return;
        Set<String> canonicas = CategoryGroups.canonicalCategories();
        java.time.OffsetDateTime now = Timestamps.now();
        try {
            for (var entry : statsNode.properties()) {
                String categoria = entry.getKey();
                if (!canonicas.contains(categoria)) {
                    LOG.warn("[DB] categoria_stats: descartando clave no canónica '{}' " +
                            "(no está en CategoryGroups.canonicalCategories())", categoria);
                    continue;
                }
                JsonNode v = entry.getValue();
                jdbc.update(
                        "INSERT INTO categoria_stats " +
                        "(categoria, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high, updated_at) " +
                        "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?) " +
                        "ON CONFLICT(categoria) DO UPDATE SET " +
                        "n=excluded.n, mean=excluded.mean, median=excluded.median, mode=excluded.mode, " +
                        "std=excluded.std, cv=excluded.cv, q1=excluded.q1, q3=excluded.q3, iqr=excluded.iqr, " +
                        "mad=excluded.mad, fence_low=excluded.fence_low, fence_high=excluded.fence_high, " +
                        "updated_at=excluded.updated_at",
                        ps -> {
                            ps.setString(1, categoria);
                            ps.setInt(2, v.path("n").asInt(0));
                            ps.setLong(3, v.path("mean").asLong(0));
                            ps.setLong(4, v.path("median").asLong(0));
                            ps.setLong(5, v.path("mode").asLong(0));
                            ps.setLong(6, v.path("std").asLong(0));
                            ps.setDouble(7, v.path("cv").asDouble(0));
                            ps.setLong(8, v.path("q1").asLong(0));
                            ps.setLong(9, v.path("q3").asLong(0));
                            ps.setLong(10, v.path("iqr").asLong(0));
                            ps.setLong(11, v.path("mad").asLong(0));
                            ps.setLong(12, v.path("fence_low").asLong(0));
                            ps.setLong(13, v.path("fence_high").asLong(0));
                            ps.setObject(14, now);
                        });
            }
        } catch (Exception e) {
            LOG.warn("[DB] Error guardando categoria_stats: {}", e.getMessage());
            Sql.marcarRollback();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void guardarGruposStats(JsonNode statsNode) {
        if (statsNode == null || !statsNode.isObject()) return;
        java.time.OffsetDateTime now = Timestamps.now();
        try {
            for (var entry : statsNode.properties()) {
                String grupo = entry.getKey();
                JsonNode v = entry.getValue();
                if (grupo.isBlank()) continue;
                jdbc.update(
                        "INSERT INTO grupo_precio_stats " +
                        "(grupo, etiqueta, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high, updated_at) " +
                        "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) " +
                        "ON CONFLICT(grupo) DO UPDATE SET " +
                        "etiqueta=excluded.etiqueta, n=excluded.n, mean=excluded.mean, median=excluded.median, " +
                        "mode=excluded.mode, std=excluded.std, cv=excluded.cv, q1=excluded.q1, q3=excluded.q3, " +
                        "iqr=excluded.iqr, mad=excluded.mad, fence_low=excluded.fence_low, " +
                        "fence_high=excluded.fence_high, updated_at=excluded.updated_at",
                        ps -> {
                            ps.setString(1, grupo);
                            ps.setString(2, v.path("etiqueta").asText(grupo));
                            ps.setInt(3, v.path("n").asInt(0));
                            ps.setLong(4, v.path("mean").asLong(0));
                            ps.setLong(5, v.path("median").asLong(0));
                            ps.setLong(6, v.path("mode").asLong(0));
                            ps.setLong(7, v.path("std").asLong(0));
                            ps.setDouble(8, v.path("cv").asDouble(0));
                            ps.setLong(9, v.path("q1").asLong(0));
                            ps.setLong(10, v.path("q3").asLong(0));
                            ps.setLong(11, v.path("iqr").asLong(0));
                            ps.setLong(12, v.path("mad").asLong(0));
                            ps.setLong(13, v.path("fence_low").asLong(0));
                            ps.setLong(14, v.path("fence_high").asLong(0));
                            ps.setObject(15, now);
                        });
            }
        } catch (Exception e) {
            LOG.warn("[DB] Error guardando grupo_precio_stats: {}", e.getMessage());
            Sql.marcarRollback();
        }
    }

    @Override
    public Map<String, GrupoStats> paraGrupos(Collection<String> grupos) {
        Map<String, GrupoStats> result = new LinkedHashMap<>();
        if (grupos == null || grupos.isEmpty()) return result;
        try {
            jdbc.query(
                "SELECT grupo, etiqueta, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high " +
                "FROM grupo_precio_stats WHERE grupo = ANY(?) ORDER BY grupo",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", grupos.toArray())),
                rs -> {
                    result.put(rs.getString("grupo"), new GrupoStats(
                            rs.getString("etiqueta"),
                            rs.getInt("n"), rs.getLong("mean"), rs.getLong("median"), rs.getLong("mode"),
                            rs.getLong("std"), rs.getDouble("cv"), rs.getLong("q1"), rs.getLong("q3"),
                            rs.getLong("iqr"), rs.getLong("mad"), rs.getLong("fence_low"), rs.getLong("fence_high")));
                });
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando grupo_precio_stats: {}", e.getMessage());
        }
        return result;
    }

    @Override
    public Map<String, SegmentoConStats> paraSegmentos(Collection<String> slugs) {
        Map<String, SegmentoConStats> result = new LinkedHashMap<>();
        if (slugs == null || slugs.isEmpty()) return result;
        try {
            jdbc.query(
                "SELECT s.slug, s.etiqueta, t.n, t.mean, t.median, t.mode, t.std, t.cv, t.q1, t.q3, t.iqr, t.mad, " +
                "t.fence_low, t.fence_high FROM segmento_precio_stats t JOIN segmento s ON s.id = t.segmento_id " +
                "WHERE s.slug = ANY(?) ORDER BY s.slug",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", slugs.toArray())),
                rs -> {
                    result.put(rs.getString("slug"), new SegmentoConStats(rs.getString("etiqueta"), new SegmentoStats(
                            rs.getInt("n"), rs.getLong("mean"), rs.getLong("median"), rs.getLong("mode"),
                            rs.getLong("std"), rs.getDouble("cv"), rs.getLong("q1"), rs.getLong("q3"),
                            rs.getLong("iqr"), rs.getLong("mad"), rs.getLong("fence_low"), rs.getLong("fence_high"))));
                });
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando segmento_precio_stats: {}", e.getMessage());
        }
        return result;
    }

    @Override
    public Map<String, CategoriaStats> cargarCategoriaStats() {
        Map<String, CategoriaStats> result = new LinkedHashMap<>();
        try {
            jdbc.query(
                "SELECT categoria, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high " +
                "FROM categoria_stats ORDER BY categoria",
                rs -> {
                    result.put(rs.getString("categoria"), new CategoriaStats(
                            rs.getInt("n"), rs.getLong("mean"), rs.getLong("median"), rs.getLong("mode"),
                            rs.getLong("std"), rs.getDouble("cv"), rs.getLong("q1"), rs.getLong("q3"),
                            rs.getLong("iqr"), rs.getLong("mad"), rs.getLong("fence_low"), rs.getLong("fence_high")));
                });
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando categoria_stats: {}", e.getMessage());
        }
        return result;
    }
}

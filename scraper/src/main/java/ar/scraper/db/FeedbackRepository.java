package ar.scraper.db;

import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.feedback.RecomendacionEvento;
import ar.scraper.feedback.RecomendacionEventoRegistrado;

import ar.scraper.feedback.FeedbackPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

@Repository
class FeedbackRepository implements FeedbackPort {

    private static final Logger LOG = LoggerFactory.getLogger(FeedbackRepository.class);

    private final JdbcTemplate jdbc;

    FeedbackRepository(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public void guardarOutfitFeedbackItem(UUID usuarioId, String genero, String slot, String url,
                                   boolean liked, String estilo) {
        try {
            jdbc.update("""
                    INSERT INTO outfit_feedback_item
                        (usuario_id, genero, slot, url, liked, estilo, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, ps -> {
                ps.setObject(1, usuarioId);
                ps.setString(2, genero);
                ps.setString(3, slot);
                ps.setString(4, url);
                ps.setBoolean(5, liked);
                ps.setString(6, StringUtils.isBlank(estilo) ? "gym" : estilo);
                ps.setObject(7, Timestamps.now());
            });
        } catch (Exception e) {
            LOG.warn("[DB] Error guardando outfit feedback item: {}", e.getMessage());
        }
    }

    @Override
    public List<OutfitItemRow> obtenerOutfitFeedback(UUID usuarioId) {
        List<OutfitItemRow> result = new ArrayList<>();
        try {
            jdbc.query("SELECT slot, url, liked, estilo FROM outfit_feedback_item WHERE usuario_id=?",
                    ps -> ps.setObject(1, usuarioId),
                    rs -> {
                        String estilo = rs.getString("estilo");
                        result.add(new OutfitItemRow(
                                rs.getString("slot"),
                                rs.getString("url"),
                                rs.getBoolean("liked"),
                                (StringUtils.isBlank(estilo)) ? "gym" : estilo));
                    });
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando outfit feedback item: {}", e.getMessage());
        }
        return result;
    }

    @Override
    public void limpiarOutfitFeedback(UUID usuarioId) {
        try {
            jdbc.update("DELETE FROM outfit_feedback_item WHERE usuario_id=?", ps -> ps.setObject(1, usuarioId));
        } catch (Exception e) {
            LOG.warn("[DB] Error limpiando outfit feedback: {}", e.getMessage());
        }
    }

    @Override
    public void limpiarOutfitFeedback(UUID usuarioId, String estilo) {
        if (StringUtils.isBlank(estilo)) return;
        try {
            jdbc.update("DELETE FROM outfit_feedback_item WHERE usuario_id=? AND estilo=?", ps -> {
                ps.setObject(1, usuarioId);
                ps.setString(2, estilo);
            });
        } catch (Exception e) {
            LOG.warn("[DB] Error limpiando outfit feedback (estilo={}): {}", estilo, e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void guardarCategoriaDismiss(UUID usuarioId, String categoria) {
        if (StringUtils.isBlank(categoria)) return;
        try {
            Boolean existe = jdbc.query("SELECT 1 FROM categoria_dismiss WHERE usuario_id=? AND categoria=?",
                    ps -> {
                        ps.setObject(1, usuarioId);
                        ps.setString(2, categoria);
                    }, ResultSet::next);
            if (Boolean.TRUE.equals(existe)) return;
            jdbc.update("""
                    INSERT INTO categoria_dismiss (usuario_id, categoria, created_at)
                    VALUES (?, ?, ?)
                    """, ps -> {
                ps.setObject(1, usuarioId);
                ps.setString(2, categoria);
                ps.setObject(3, Timestamps.now());
            });
        } catch (Exception e) {
            LOG.warn("[DB] Error guardando categoria dismiss: {}", e.getMessage());
            Sql.marcarRollback();
        }
    }

    @Override
    public void borrarCategoriaDismiss(UUID usuarioId, String categoria) {
        if (StringUtils.isBlank(categoria)) return;
        try {
            jdbc.update("DELETE FROM categoria_dismiss WHERE usuario_id=? AND categoria=?", ps -> {
                ps.setObject(1, usuarioId);
                ps.setString(2, categoria);
            });
        } catch (Exception e) {
            LOG.warn("[DB] Error borrando categoria dismiss: {}", e.getMessage());
        }
    }

    @Override
    public Set<String> obtenerCategoriaDismiss(UUID usuarioId) {
        Set<String> result = new HashSet<>();
        try {
            jdbc.query("SELECT categoria FROM categoria_dismiss WHERE usuario_id=?",
                    ps -> ps.setObject(1, usuarioId),
                    rs -> {
                        result.add(rs.getString("categoria"));
                    });
        } catch (Exception e) {
            LOG.warn("[DB] Error cargando categoria dismiss: {}", e.getMessage());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void guardarRecomendacionEventos(UUID usuarioId, List<RecomendacionEvento> eventos) {
        if (eventos.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO recomendacion_evento (usuario_id, producto_url, tipo, dwell_ms, posicion)
                VALUES (?, ?, ?, ?, ?)
                """, eventos, eventos.size(), (ps, e) -> {
            ps.setObject(1, usuarioId);
            ps.setString(2, e.url());
            ps.setString(3, e.tipo());
            ps.setObject(4, e.dwellMs(), java.sql.Types.INTEGER);
            ps.setObject(5, e.posicion(), java.sql.Types.INTEGER);
        });
    }

    @Override
    public List<RecomendacionEventoRegistrado> obtenerRecomendacionEventos(int limite) {
        return jdbc.query("""
                SELECT usuario_id, producto_url, tipo, dwell_ms, posicion, ocurrido_en
                FROM (SELECT id, usuario_id, producto_url, tipo, dwell_ms, posicion, ocurrido_en
                      FROM recomendacion_evento
                      ORDER BY ocurrido_en DESC, id DESC
                      LIMIT ?) recientes
                ORDER BY ocurrido_en, id
                """, (rs, i) -> new RecomendacionEventoRegistrado(
                rs.getObject("usuario_id", UUID.class),
                rs.getString("producto_url"),
                rs.getString("tipo"),
                rs.getObject("dwell_ms", Integer.class),
                rs.getObject("posicion", Integer.class),
                rs.getObject("ocurrido_en", java.time.OffsetDateTime.class).toInstant()), limite);
    }

    @Override
    public List<RecomendacionEventoRegistrado> obtenerRecomendacionEventos(UUID usuarioId, int limite) {
        return jdbc.query("""
                SELECT usuario_id, producto_url, tipo, dwell_ms, posicion, ocurrido_en
                FROM recomendacion_evento
                WHERE usuario_id = ?
                ORDER BY ocurrido_en DESC, id DESC
                LIMIT ?
                """, (rs, i) -> new RecomendacionEventoRegistrado(
                rs.getObject("usuario_id", UUID.class),
                rs.getString("producto_url"),
                rs.getString("tipo"),
                rs.getObject("dwell_ms", Integer.class),
                rs.getObject("posicion", Integer.class),
                rs.getObject("ocurrido_en", java.time.OffsetDateTime.class).toInstant()), usuarioId, limite);
    }
}

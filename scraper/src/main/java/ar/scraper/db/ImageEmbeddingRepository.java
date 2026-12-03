package ar.scraper.db;

import ar.scraper.outfits.ImageEmbeddingPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

@Repository
class ImageEmbeddingRepository implements ImageEmbeddingPort {

    private static final int FETCH_SIZE = 500;

    private final JdbcTemplate jdbc;

    ImageEmbeddingRepository(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.jdbc.setFetchSize(FETCH_SIZE);
    }

    @Override
    @Transactional(readOnly = true, rollbackFor = Exception.class)
    public void leerIndumentariaActiva(String versionModelo, Fila fila) {
        jdbc.query("""
                SELECT e.url, e.dim, e.embedding
                FROM image_embeddings e
                WHERE e.model_version = ?
                  AND EXISTS (SELECT 1 FROM productos p
                              WHERE p.imagen_url = e.url
                                AND p.activo IS NOT FALSE
                                AND p.rubro = 'indumentaria')
                """, ps -> ps.setString(1, versionModelo),
                (RowCallbackHandler) rs -> fila.aceptar(rs.getString(1), rs.getInt(2), rs.getBytes(3)));
    }
}

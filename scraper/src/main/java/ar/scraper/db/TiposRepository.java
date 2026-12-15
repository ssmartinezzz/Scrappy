package ar.scraper.db;

import ar.scraper.model.PersistenciaException;
import ar.scraper.tipoproducto.TiposPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Set;

@Repository
class TiposRepository implements TiposPort {

    private static final Logger LOG = LoggerFactory.getLogger(TiposRepository.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    TiposRepository(DataSource dataSource, PlatformTransactionManager txManager) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.tx = new TransactionTemplate(txManager);
    }

    @Override
    public List<FilaDeTipo> filasPorRevisar(Set<String> categorias, String despuesDeUrl, int limite) {
        return TiposSql.filasPorRevisar(jdbc, categorias, despuesDeUrl, limite);
    }

    @Override
    public int asignar(List<Asignacion> asignaciones) {
        try {
            Integer escritas = tx.execute(status -> TiposSql.asignar(jdbc, asignaciones));
            return escritas == null ? 0 : escritas;
        } catch (Exception e) {
            LOG.error("[DB] No se pudo asignar el tipo de {} producto(s): {}", asignaciones.size(), e.getMessage(), e);
            throw new PersistenciaException("No se pudo asignar el tipo de " + asignaciones.size() + " producto(s)", e);
        }
    }
}

package ar.scraper.db;

import ar.scraper.catalog.AtributosPort;
import ar.scraper.model.PersistenciaException;
import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Repository
class AtributosRepository implements AtributosPort {

    private static final Logger LOG = LoggerFactory.getLogger(AtributosRepository.class);

    private static final String SQL_SIN_FILA = AtributosSql.FAMILIAS.stream()
            .map(FamiliaDeAtributosSql::sqlSinFila)
            .collect(Collectors.joining("\nUNION ALL\n"));

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    AtributosRepository(DataSource dataSource, PlatformTransactionManager txManager) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.tx = new TransactionTemplate(txManager);
    }

    @Override
    public int guardar(List<AtributosDeProducto> atributos) {
        if (atributos == null || atributos.isEmpty()) return 0;
        List<AtributosDeProducto> soportados = atributos.stream()
                .filter(a -> a.atributos() != null && AtributosSql.soportado(a.atributos()))
                .toList();
        try {
            Integer escritas = tx.execute(status -> AtributosSql.guardar(jdbc, soportados));
            return escritas == null ? 0 : escritas;
        } catch (Exception e) {
            LOG.error("[DB] No se pudieron guardar los atributos de {} producto(s) de {}: {}",
                    soportados.size(), atributos.size(), e.getMessage(), e);
            throw new PersistenciaException("No se pudieron guardar los atributos de "
                    + soportados.size() + " producto(s)", e);
        }
    }

    @Override
    public List<Product> productosSinAtributos(int limite) {
        List<Product> faltantes = new ArrayList<>();
        jdbc.query("SELECT * FROM (" + SQL_SIN_FILA + ") faltantes ORDER BY url LIMIT ?",
                ps -> ps.setInt(1, limite),
                rs -> {
                    faltantes.add(Product.builder()
                            .sitio(rs.getString("sitio"))
                            .nombre(rs.getString("nombre"))
                            .url(rs.getString("url"))
                            .categoria(rs.getString("categoria"))
                            .rubro(rs.getString("rubro"))
                            .subCategoria(StringUtils.defaultString(rs.getString("sub_categoria")))
                            .build());
                });
        return faltantes;
    }
}

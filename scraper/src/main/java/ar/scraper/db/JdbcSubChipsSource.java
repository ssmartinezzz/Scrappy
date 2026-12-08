package ar.scraper.db;

import ar.scraper.catalog.SubChipsSource;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@DependsOnDatabaseInitialization
class JdbcSubChipsSource implements SubChipsSource {

    private final JdbcTemplate jdbc;
    private volatile Map<String, List<SubChip>> cargado;

    JdbcSubChipsSource(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public Map<String, List<SubChip>> porCategoria() {
        Map<String, List<SubChip>> actual = cargado;
        if (actual == null) {
            actual = Sql.traducir(this::leer);
            cargado = actual;
        }
        return actual;
    }

    private Map<String, List<SubChip>> leer() {
        Map<String, List<SubChip>> porCategoria = new LinkedHashMap<>();
        jdbc.query("SELECT categoria, sub_categoria, etiqueta FROM sub_categoria_chip ORDER BY categoria, orden",
                rs -> {
                    porCategoria.computeIfAbsent(rs.getString("categoria"), k -> new ArrayList<>())
                            .add(new SubChip(rs.getString("sub_categoria"), rs.getString("etiqueta")));
                });
        porCategoria.replaceAll((categoria, chips) -> List.copyOf(chips));
        return Map.copyOf(porCategoria);
    }
}

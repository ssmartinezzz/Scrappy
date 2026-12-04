package ar.scraper.db;

import ar.scraper.model.atributos.Atributos;
import org.springframework.jdbc.core.RowMapper;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

final class FamiliaDeAtributosSql<A extends Atributos> {

    private final List<String> categorias;
    private final String tabla;
    private final Class<A> tipo;
    private final List<ColumnaDeAtributo<A>> columnas;
    private final List<ColumnaDeAtributo<A>> escritas;
    private final RowMapper<A> lector;

    FamiliaDeAtributosSql(String categoria, String tabla, Class<A> tipo, List<ColumnaDeAtributo<A>> columnas,
                          RowMapper<A> lector) {
        this(List.of(categoria), tabla, tipo, columnas, lector);
    }

    FamiliaDeAtributosSql(Collection<String> categorias, String tabla, Class<A> tipo,
                          List<ColumnaDeAtributo<A>> columnas, RowMapper<A> lector) {
        this.categorias = categorias.stream().sorted().toList();
        this.tabla = tabla;
        this.tipo = tipo;
        this.columnas = List.copyOf(columnas);
        this.escritas = this.columnas.stream().filter(c -> !c.soloLectura()).toList();
        this.lector = lector;
    }

    List<String> categorias() {
        return categorias;
    }

    private String categoriasEnSql() {
        return categorias.stream().map(c -> "'" + c + "'").collect(Collectors.joining(", "));
    }

    String tabla() {
        return tabla;
    }

    Class<A> tipo() {
        return tipo;
    }

    RowMapper<A> lector() {
        return lector;
    }

    String sqlUpsert() {
        String nombres = escritas.stream().map(ColumnaDeAtributo::columna).collect(Collectors.joining(", "));
        String marcadores = escritas.stream().map(ColumnaDeAtributo::marcador).collect(Collectors.joining(", "));
        String asignaciones = escritas.stream().map(c -> c.columna() + " = EXCLUDED." + c.columna())
                .collect(Collectors.joining(",\n    "));
        return "INSERT INTO " + tabla + " (url, " + nombres + ", actualizado_at)\n"
                + "SELECT p.url, " + marcadores + ", now() FROM productos p WHERE p.url = ?\n"
                + "ON CONFLICT (url) DO UPDATE SET\n    " + asignaciones + ",\n    actualizado_at = now()";
    }

    String sqlSelect(boolean porUrl) {
        List<String> selects = new ArrayList<>();
        selects.add("a.url AS url");
        List<String> joins = new ArrayList<>();
        for (ColumnaDeAtributo<A> c : columnas) {
            selects.add(c.lectura());
            if (c.join() != null) joins.add(c.join());
        }
        return "SELECT " + String.join(", ", selects) + " FROM " + tabla + " a "
                + String.join(" ", joins) + (porUrl ? " WHERE a.url = ANY(?)" : "") + " ORDER BY a.url";
    }

    String sqlSinFila() {
        return "SELECT p.url, p.sitio, p.nombre, p.categoria, p.rubro, p.sub_categoria FROM productos p WHERE p.activo "
                + "AND p.categoria IN (" + categoriasEnSql() + ") "
                + "AND NOT EXISTS (SELECT 1 FROM " + tabla + " a WHERE a.url = p.url)";
    }

    String sqlLimpiarOtrasCategorias() {
        return "DELETE FROM " + tabla + " a USING productos p WHERE p.url = a.url "
                + "AND (p.categoria IS NULL OR p.categoria NOT IN (" + categoriasEnSql() + "))";
    }

    void enlazar(PreparedStatement ps, String url, Atributos atributos) throws SQLException {
        A tipado = tipo.cast(atributos);
        int i = 1;
        for (ColumnaDeAtributo<A> c : escritas) c.enlazar(ps, i++, tipado);
        ps.setString(i, url);
    }
}

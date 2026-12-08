package ar.scraper.db;

import ar.scraper.model.atributos.Atributos;
import org.apache.commons.lang3.StringUtils;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

final class ColumnaDeAtributo<A extends Atributos> {

    @FunctionalInterface
    interface Enlace<A> {
        void enlazar(PreparedStatement ps, int indice, A atributos) throws SQLException;
    }

    private final String columna;
    private final String marcador;
    private final String lectura;
    private final String join;
    private final Enlace<A> enlace;
    private final boolean soloLectura;

    private ColumnaDeAtributo(String columna, String marcador, String lectura, String join, Enlace<A> enlace) {
        this(columna, marcador, lectura, join, enlace, false);
    }

    private ColumnaDeAtributo(String columna, String marcador, String lectura, String join, Enlace<A> enlace,
                              boolean soloLectura) {
        this.columna = columna;
        this.marcador = marcador;
        this.lectura = lectura;
        this.join = join;
        this.enlace = enlace;
        this.soloLectura = soloLectura;
    }

    boolean soloLectura() {
        return soloLectura;
    }

    String columna() {
        return columna;
    }

    String marcador() {
        return marcador;
    }

    String lectura() {
        return lectura;
    }

    String join() {
        return join;
    }

    void enlazar(PreparedStatement ps, int indice, A atributos) throws SQLException {
        enlace.enlazar(ps, indice, atributos);
    }

    static <A extends Atributos> ColumnaDeAtributo<A> lookup(String columna, String tabla, String alias,
                                                              Function<A, String> nombre) {
        String uniones = "l_" + alias;
        return new ColumnaDeAtributo<>(columna,
                "(SELECT id FROM " + tabla + " WHERE nombre = ?)",
                uniones + ".nombre AS " + alias,
                "LEFT JOIN " + tabla + " " + uniones + " ON " + uniones + ".id = a." + columna,
                (ps, i, a) -> {
                    String valor = nombre.apply(a);
                    if (StringUtils.isBlank(valor)) ps.setNull(i, Types.VARCHAR);
                    else ps.setString(i, valor);
                });
    }

    static <A extends Atributos> ColumnaDeAtributo<A> deProducto(String columna) {
        return new ColumnaDeAtributo<>(columna, null, "p." + columna + " AS " + columna,
                "JOIN productos p ON p.url = a.url", (ps, i, a) -> { }, true);
    }

    static <A extends Atributos> ColumnaDeAtributo<A> entero(String columna, ToIntFunction<A> valor) {
        return new ColumnaDeAtributo<>(columna, "?", "a." + columna, null, (ps, i, a) -> {
            int v = valor.applyAsInt(a);
            if (v == 0) ps.setNull(i, Types.INTEGER);
            else ps.setInt(i, v);
        });
    }

    static <A extends Atributos> ColumnaDeAtributo<A> decimal(String columna, ToDoubleFunction<A> valor) {
        return new ColumnaDeAtributo<>(columna, "?", "a." + columna, null, (ps, i, a) -> {
            double v = valor.applyAsDouble(a);
            if (v <= 0.0) ps.setNull(i, Types.DOUBLE);
            else ps.setDouble(i, v);
        });
    }

    static <A extends Atributos> ColumnaDeAtributo<A> texto(String columna, Function<A, String> valor) {
        return new ColumnaDeAtributo<>(columna, "?", "a." + columna, null, (ps, i, a) -> {
            String v = valor.apply(a);
            if (StringUtils.isBlank(v)) ps.setNull(i, Types.VARCHAR);
            else ps.setString(i, v);
        });
    }

    static <A extends Atributos> ColumnaDeAtributo<A> booleana(String columna, Predicate<A> valor) {
        return new ColumnaDeAtributo<>(columna, "?", "a." + columna, null,
                (ps, i, a) -> ps.setBoolean(i, valor.test(a)));
    }
}

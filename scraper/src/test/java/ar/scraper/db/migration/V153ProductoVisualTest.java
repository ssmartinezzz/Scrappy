package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Base de datos")
@Feature("Atributos visuales como dato")
@DisplayName("V153 — fit/estampado/escote/color live in producto_visual behind four lookups, unknown is NULL and a blank never erases a known value")
class V153ProductoVisualTest extends PostgresTestBase {

    private static final String SQLSTATE_FK = "23503";
    private static final String SQLSTATE_CHECK = "23514";

    private interface Cuerpo {
        void correr(Statement st) throws Exception;
    }

    @Test
    @DisplayName("the four lookups hold the vocabularies the scorer and the palette can emit")
    void lookupsAreSeeded() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(column(st, "SELECT nombre FROM fit ORDER BY nombre"))
                    .containsExactly("entallado", "oversize", "regular");
            assertThat(column(st, "SELECT nombre FROM estampado ORDER BY nombre"))
                    .containsExactly("estampado", "liso");
            assertThat(column(st, "SELECT nombre FROM escote ORDER BY nombre"))
                    .containsExactly("capucha", "con cuello", "cuello redondo", "en v");
            assertThat(column(st, "SELECT nombre FROM color ORDER BY nombre"))
                    .containsExactly("amarillo", "azul", "beige", "blanco", "celeste", "gris", "marron",
                            "naranja", "negro", "rojo", "rosa", "verde", "violeta");
        }
    }

    @Test
    @DisplayName("productos no longer carries the four columns")
    void productosLostTheColumns() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(scalar(st, "SELECT count(*) FROM information_schema.columns WHERE table_name = 'productos' "
                    + "AND column_name IN ('fit', 'estampado', 'escote', 'color_dominante')")).isZero();
        }
    }

    @Test
    @DisplayName("a lookup id that does not exist and a row with nothing known are both rejected")
    void constraints() throws Exception {
        enTransaccion(st -> {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio) VALUES ('uno', 'V153 Base', 'P', 1)");
            assertThatThrownBy(() -> st.execute("INSERT INTO producto_visual (url, fit_id) VALUES ('uno', 32000)"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(SQLSTATE_FK));
        });
        enTransaccion(st -> {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio) VALUES ('uno', 'V153 Base', 'P', 1)");
            assertThatThrownBy(() -> st.execute("INSERT INTO producto_visual (url) VALUES ('uno')"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(SQLSTATE_CHECK));
        });
    }

    @Test
    @DisplayName("deleting a producto deletes its producto_visual row")
    void cascade() throws Exception {
        enTransaccion(st -> {
            upsert(st, fila("uno", "oversize", "", "", "azul"));
            assertThat(scalar(st, "SELECT count(*) FROM producto_visual")).isEqualTo(1);

            st.execute("DELETE FROM productos WHERE url = 'uno'");

            assertThat(scalar(st, "SELECT count(*) FROM producto_visual")).isZero();
        });
    }

    @Test
    @DisplayName("sp_upsert_run writes a row only when something is known, and stores an unknown name as NULL")
    void upsertWritesKnownValuesOnly() throws Exception {
        enTransaccion(st -> {
            upsert(st, fila("completa", "oversize", "liso", "capucha", "azul"));
            upsert(st, fila("solo-color", "", "", "", "rojo"));
            upsert(st, fila("vacia", "", "", "", ""));
            upsert(st, fila("desconocida", "ajustadisimo", "", "", "turquesa"));
            upsert(st, fila("mezcla", "ajustadisimo", "liso", "", ""));

            assertThat(visual(st, "completa")).isEqualTo("oversize/liso/capucha/azul");
            assertThat(visual(st, "solo-color")).isEqualTo("NULL/NULL/NULL/rojo");
            assertThat(visual(st, "vacia")).isNull();
            assertThat(visual(st, "desconocida")).isNull();
            assertThat(visual(st, "mezcla")).isEqualTo("NULL/liso/NULL/NULL");
        });
    }

    @Test
    @DisplayName("a blank or unknown value in a later upsert never erases a known one, and a known value replaces it")
    void upsertPreservesAndRefreshes() throws Exception {
        enTransaccion(st -> {
            upsert(st, fila("uno", "oversize", "liso", "capucha", "azul"));

            upsert(st, fila("uno", "", "", "", ""));
            assertThat(visual(st, "uno")).isEqualTo("oversize/liso/capucha/azul");

            upsert(st, fila("uno", "ajustadisimo", "", "", "turquesa"));
            assertThat(visual(st, "uno")).isEqualTo("oversize/liso/capucha/azul");

            upsert(st, fila("uno", "regular", "", "", "negro"));
            assertThat(visual(st, "uno")).isEqualTo("regular/liso/capucha/negro");
        });
    }

    @Test
    @DisplayName("with p_include_visual = false the upsert leaves producto_visual alone")
    void upsertWithoutVisualWritesNothing() throws Exception {
        enTransaccion(st -> {
            upsert(st, fila("uno", "oversize", "", "", "azul"), false);
            assertThat(visual(st, "uno")).isNull();

            upsert(st, fila("uno", "oversize", "", "", "azul"), true);
            upsert(st, fila("uno", "regular", "liso", "", "negro"), false);
            assertThat(visual(st, "uno")).isEqualTo("oversize/NULL/NULL/azul");
        });
    }

    @Test
    @DisplayName("the documented rollback puts the four columns back on productos with their values and drops the tables")
    void rollback() throws Exception {
        enTransaccion(st -> {
            upsert(st, fila("con", "oversize", "liso", "capucha", "azul"));
            upsert(st, fila("parcial", "", "", "", "rojo"));
            upsert(st, fila("sin", "", "", "", ""));

            st.execute(DocumentedRollback.sqlFor("V153"));

            assertThat(scalar(st, "SELECT count(*) FROM information_schema.tables WHERE table_name IN "
                    + "('producto_visual', 'fit', 'estampado', 'escote', 'color')")).isZero();
            assertThat(text(st, "SELECT fit || '/' || estampado || '/' || escote || '/' || color_dominante "
                    + "FROM productos WHERE url = 'con'")).isEqualTo("oversize/liso/capucha/azul");
            assertThat(text(st, "SELECT fit || '/' || estampado || '/' || escote || '/' || color_dominante "
                    + "FROM productos WHERE url = 'parcial'")).isEqualTo("///rojo");
            assertThat(text(st, "SELECT fit || estampado || escote || color_dominante FROM productos WHERE url = 'sin'"))
                    .isEmpty();
        });
    }

    @Test
    @DisplayName("the rollback restores the values before it drops the tables and never CASCADEs")
    void rollbackOrder() {
        String sql = DocumentedRollback.sqlFor("V153");

        int agrega = sql.indexOf("ADD COLUMN fit");
        int copia = sql.indexOf("UPDATE productos");
        int sueltaVisual = sql.indexOf("DROP TABLE producto_visual");
        int sueltaLookups = sql.indexOf("DROP TABLE fit");

        assertThat(agrega).isNotNegative();
        assertThat(copia).isGreaterThan(agrega);
        assertThat(sueltaVisual).as("the rows are copied back before the table goes").isGreaterThan(copia);
        assertThat(sueltaLookups).as("lookups go after the table that references them").isGreaterThan(sueltaVisual);
        assertThat(sql).doesNotContain("CASCADE");
    }

    private static String fila(String url, String fit, String estampado, String escote, String color) {
        return "{\"url\":\"" + url + "\",\"sitio\":\"V153 Base\",\"nombre\":\"P\",\"precio\":100,\"categoria\":\"Buzo\","
                + "\"rubro\":\"indumentaria\",\"now\":\"2026-12-04T00:00:00Z\",\"fecha\":\"2026-12-04\","
                + "\"fit\":\"" + fit + "\",\"estampado\":\"" + estampado + "\",\"escote\":\"" + escote
                + "\",\"colorDominante\":\"" + color + "\"}";
    }

    private static void upsert(Statement st, String fila) throws SQLException {
        upsert(st, fila, true);
    }

    private static void upsert(Statement st, String fila, boolean conVisual) throws SQLException {
        try (PreparedStatement ps = st.getConnection().prepareStatement("SELECT sp_upsert_run(?::jsonb, ?)")) {
            ps.setString(1, "[" + fila + "]");
            ps.setBoolean(2, conVisual);
            ps.execute();
        }
    }

    private static String visual(Statement st, String url) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT coalesce(f.nombre, 'NULL') || '/' || coalesce(e.nombre, 'NULL') || '/' "
                + "|| coalesce(s.nombre, 'NULL') || '/' || coalesce(c.nombre, 'NULL') FROM producto_visual v "
                + "LEFT JOIN fit f ON f.id = v.fit_id LEFT JOIN estampado e ON e.id = v.estampado_id "
                + "LEFT JOIN escote s ON s.id = v.escote_id LEFT JOIN color c ON c.id = v.color_id "
                + "WHERE v.url = '" + url + "'")) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private void enTransaccion(Cuerpo cuerpo) throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                        + "VALUES ('V153 Base', 'v153base', 'shopify', false, NULL, 'config')");
                cuerpo.correr(st);
            } finally {
                c.rollback();
            }
        }
    }

    private static String text(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as(sql).isTrue();
            return rs.getString(1);
        }
    }

    private static long scalar(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static List<String> column(Statement st, String sql) throws SQLException {
        List<String> valores = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) valores.add(rs.getString(1));
        }
        return valores;
    }
}

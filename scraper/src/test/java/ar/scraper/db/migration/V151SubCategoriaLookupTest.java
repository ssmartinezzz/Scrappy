package ar.scraper.db.migration;

import ar.scraper.aggregator.normalize.SubcategoryResolver;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Base de datos")
@Feature("Subcategoría como dato")
@DisplayName("V151 — sub_categoria is a closed vocabulary, blank is NULL, and the upsert never loses a batch to an unknown sub")
class V151SubCategoriaLookupTest extends PostgresTestBase {

    private static final String SQLSTATE_FK = "23503";

    private interface Cuerpo {
        void correr(Statement st) throws Exception;
    }

    @Test
    @DisplayName("productos.sub_categoria and sitio_categoria.sub_categoria reject a value outside the vocabulary and admit a seeded one and NULL")
    void foreignKeys() throws Exception {
        enTransaccion(st -> {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria, sub_categoria) VALUES ('uno', 'V151 Base', 'P', 1, 'Buzo', 'hoodie')");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria, sub_categoria) VALUES ('nulo', 'V151 Base', 'P', 1, 'Buzo', NULL)");
            assertThatThrownBy(() -> st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria, sub_categoria) VALUES ('x', 'V151 Base', 'P', 1, 'Buzo', 'urbano')"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(SQLSTATE_FK));
        });
        enTransaccion(st -> {
            st.execute("INSERT INTO sitio_categoria (sitio_key, origen_id, nombre, es_servicio, categoria, sub_categoria) VALUES ('v151base', 1, 'Heladeras', false, 'Heladera', 'Freezer')");
            assertThatThrownBy(() -> st.execute("INSERT INTO sitio_categoria (sitio_key, origen_id, nombre, es_servicio, categoria, sub_categoria) VALUES ('v151base', 2, 'X', false, 'Heladera', 'inexistente')"))
                    .isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(SQLSTATE_FK));
        });
    }

    @Test
    @DisplayName("a blank sub written by an INSERT, an UPDATE or the column default is NULL, never the empty sentinel")
    void blankIsNull() throws Exception {
        enTransaccion(st -> {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio) VALUES ('sin-columna', 'V151 Base', 'P', 1)");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, sub_categoria) VALUES ('vacio', 'V151 Base', 'P', 1, '')");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, sub_categoria) VALUES ('espacio', 'V151 Base', 'P', 1, '  ')");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria, sub_categoria) VALUES ('pisada', 'V151 Base', 'P', 1, 'Buzo', 'hoodie')");
            st.execute("UPDATE productos SET sub_categoria = '' WHERE url = 'pisada'");

            assertThat(scalar(st, "SELECT count(*) FROM productos WHERE sub_categoria IS NULL")).isEqualTo(4);
            assertThat(scalar(st, "SELECT count(*) FROM productos WHERE sub_categoria IS NOT NULL")).isZero();
        });
    }

    @Test
    @DisplayName("sp_upsert_run stores a known sub, stores NULL for a blank or an unknown one, and keeps the other rows of the batch")
    void upsertKeepsTheBatch() throws Exception {
        enTransaccion(st -> {
            String lote = "[" + fila("conocida", "hoodie") + "," + fila("desconocida", "urbano") + "," + fila("vacia", "") + "," + fila("ausente", null) + "]";
            try (PreparedStatement ps = st.getConnection().prepareStatement("SELECT sp_upsert_run(?::jsonb, false)->>'nuevos'")) {
                ps.setString(1, lote);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertThat(rs.getString(1)).as("nuevos").isEqualTo("4");
                }
            }

            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'conocida'")).isEqualTo("hoodie");
            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'desconocida'")).isNull();
            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'vacia'")).isNull();
            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'ausente'")).isNull();
        });
    }

    @Test
    @DisplayName("every sub a resolver can emit for a category exists in the vocabulary: a new sub without its row here fails this test, not production")
    void resolversVocabularyIsSeeded() throws Exception {
        SubcategoryResolver resolver = new SubcategoryResolver();
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            Set<String> vocabulario = new HashSet<>(column(st, "SELECT nombre FROM sub_categoria"));
            List<String> sinFila = new ArrayList<>();
            List<String> categorias = column(st, "SELECT nombre FROM categoria");
            assertThat(categorias).as("categorias").isNotEmpty();
            for (String categoria : categorias) {
                for (String sub : resolver.subsPosibles(categoria)) {
                    if (!vocabulario.contains(sub)) sinFila.add(categoria + "/" + sub);
                }
            }
            assertThat(sinFila).as("subs the resolvers can emit that have no row in sub_categoria").isEmpty();
        }
    }

    @Test
    @DisplayName("the curated chips are ordered, labelled and refer to subs the vocabulary holds; a category keeps its own list")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(column(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Almacenamiento' ORDER BY orden"))
                    .containsExactly("hdd", "microsd", "nvme", "pendrive", "ssd");
            assertThat(column(st, "SELECT etiqueta FROM sub_categoria_chip WHERE categoria = 'Consola' ORDER BY orden").subList(0, 3))
                    .containsExactly("PlayStation", "Xbox", "Nintendo Switch");
            assertThat(column(st, "SELECT categoria FROM sub_categoria_chip c WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = c.sub_categoria)")).isEmpty();
            assertThat(scalar(st, "SELECT count(DISTINCT categoria) FROM sub_categoria_chip")).isGreaterThan(40);
        }
    }

    @Test
    @DisplayName("the documented rollback gives back the empty sentinel and its default, and drops the tables, the trigger and the foreign keys")
    void rollback() throws Exception {
        enTransaccion(st -> {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria, sub_categoria) VALUES ('con', 'V151 Base', 'P', 1, 'Buzo', 'hoodie')");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, categoria) VALUES ('sin', 'V151 Base', 'P', 1, 'Buzo')");

            st.execute(DocumentedRollback.sqlWithNewer("V151"));

            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'sin'")).isEmpty();
            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'con'")).isEqualTo("hoodie");
            assertThat(scalar(st, "SELECT count(*) FROM information_schema.tables WHERE table_name IN ('sub_categoria', 'sub_categoria_chip')")).isZero();
            assertThat(scalar(st, "SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_productos_sub_categoria_vacia'")).isZero();
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, sub_categoria) VALUES ('libre', 'V151 Base', 'P', 1, 'cualquiera')");
            st.execute("INSERT INTO productos (url, sitio, nombre, precio) VALUES ('defecto', 'V151 Base', 'P', 1)");
            assertThat(text(st, "SELECT sub_categoria FROM productos WHERE url = 'defecto'")).isEmpty();
        });
    }

    @Test
    @DisplayName("every sub a categoria_rubro row names is in the vocabulary")
    void vocabularyCoversTheCategoriaRubroSubs() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            Set<String> huerfanas = new TreeSet<>(column(st,
                    "SELECT sub_categoria FROM categoria_rubro WHERE length(sub_categoria) > 0 AND sub_categoria NOT IN (SELECT nombre FROM sub_categoria)"));
            assertThat(huerfanas).as("categoria_rubro subs outside the vocabulary").isEmpty();
        }
    }

    private static String fila(String url, String sub) {
        String valor = sub == null ? "" : ",\"subCategoria\":\"" + sub + "\"";
        return "{\"url\":\"" + url + "\",\"sitio\":\"V151 Base\",\"nombre\":\"P\",\"precio\":100,\"categoria\":\"Buzo\",\"rubro\":\"indumentaria\","
                + "\"now\":\"2026-12-04T00:00:00Z\",\"fecha\":\"2026-12-04\"" + valor + "}";
    }

    private void enTransaccion(Cuerpo cuerpo) throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                        + "VALUES ('V151 Base', 'v151base', 'shopify', false, NULL, 'config')");
                cuerpo.correr(st);
            } finally {
                c.rollback();
            }
        }
    }

    private static String text(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as(sql).isTrue();
            return rs.getString(1);
        }
    }

    private static long scalar(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static List<String> column(Statement st, String sql) throws Exception {
        List<String> valores = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) valores.add(rs.getString(1));
        }
        return valores;
    }
}

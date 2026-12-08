package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Persistence")
@Feature("Site registry")
@Story("V27 rollback narrows rubro, rubro_forzado and plataforma back, seed-first")
@DisplayName("V27 migration — the documented rollback actually runs")
class V27RollbackRoundTripTest extends PostgresTestBase {

    private static final String INPRO_URL = "https://inpro.ar/productos/silla-ergonomica-inpro";

    @Test
    @DisplayName("Sin productos scrapeados, el rollback borra el seed y angosta los tres CHECK")
    void rollbackDeletesSeedThenNarrowsTheThreeChecks() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlWithNewer("V145"));
                st.execute(DocumentedRollback.sqlFor("V144"));
                st.execute(DocumentedRollback.sqlFor("V143"));
                st.execute(DocumentedRollback.sqlFor("V142"));
                st.execute(DocumentedRollback.sqlFor("V141"));
                st.execute(DocumentedRollback.sqlFor("V140"));
                st.execute(DocumentedRollback.sqlFor("V139"));
                st.execute(DocumentedRollback.sqlFor("V138"));
                assertThat(domainOf(st, "productos", "chk_productos_rubro_domain")).contains("oficina");
                assertThat(domainOf(st, "sitio", "sitio_rubro_forzado_check")).contains("oficina");
                assertThat(domainOf(st, "sitio", "sitio_plataforma_check")).contains("inpro");
                assertThat(sitioKeys(st)).contains("inpro");
                assertThat(domainOf(st, "sitio", "sitio_plataforma_check")).contains("morashop");

                st.execute(DocumentedRollback.sqlFor("V127"));
                st.execute(DocumentedRollback.sqlFor("V126"));
                st.execute(DocumentedRollback.sqlFor("V125"));
                st.execute(DocumentedRollback.sqlFor("V124"));
                st.execute(DocumentedRollback.sqlFor("V123"));
                st.execute(DocumentedRollback.sqlFor("V122"));
                st.execute(DocumentedRollback.sqlFor("V121"));
                st.execute(DocumentedRollback.sqlFor("V117"));
                st.execute(DocumentedRollback.sqlFor("V116"));
                st.execute(DocumentedRollback.sqlFor("V115"));
                st.execute(DocumentedRollback.sqlFor("V91"));
                st.execute(DocumentedRollback.sqlFor("V87"));
                st.execute(DocumentedRollback.sqlFor("V76"));
                st.execute(DocumentedRollback.sqlFor("V45"));
                st.execute(DocumentedRollback.sqlFor("V44"));
                st.execute(DocumentedRollback.sqlFor("V43"));
                st.execute(DocumentedRollback.sqlFor("V30"));
                st.execute(DocumentedRollback.sqlFor("V28"));
                st.execute(DocumentedRollback.sqlFor("V27"));

                assertThat(domainOf(st, "productos", "chk_productos_rubro_domain"))
                        .containsExactlyInAnyOrder("indumentaria", "tecnologia", "suplementos");
                assertThat(domainOf(st, "sitio", "sitio_rubro_forzado_check"))
                        .containsExactlyInAnyOrder("tecnologia", "suplementos");
                assertThat(domainOf(st, "sitio", "sitio_plataforma_check"))
                        .containsExactlyInAnyOrder(
                                "tiendanube", "shopify", "vtex", "vaypol", "woocommerce",
                                "monkyforce", "maximus", "fullh4rd", "compragamer",
                                "qloud", "oscommerce");
                assertThat(sitioKeys(st))
                        .as("inpro tenia 0 productos (nunca scrapeado) -> el NOT EXISTS lo deja borrar")
                        .doesNotContain("inpro");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("Con productos de INPRO vivos, el rollback del dominio ya no aplica — y falla ruidoso")
    void rollbackIsNoLongerAvailableOnceInproHasProducts() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(DocumentedRollback.sqlWithNewer("V145"));
                st.execute(DocumentedRollback.sqlFor("V144"));
                st.execute(DocumentedRollback.sqlFor("V143"));
                st.execute(DocumentedRollback.sqlFor("V142"));
                st.execute(DocumentedRollback.sqlFor("V141"));
                st.execute(DocumentedRollback.sqlFor("V140"));
                st.execute(DocumentedRollback.sqlFor("V139"));
                st.execute(DocumentedRollback.sqlFor("V138"));
                st.execute(DocumentedRollback.sqlFor("V127"));
                st.execute(DocumentedRollback.sqlFor("V126"));
                st.execute(DocumentedRollback.sqlFor("V125"));
                st.execute(DocumentedRollback.sqlFor("V124"));
                st.execute(DocumentedRollback.sqlFor("V123"));
                st.execute(DocumentedRollback.sqlFor("V122"));
                st.execute(DocumentedRollback.sqlFor("V121"));
                st.execute(DocumentedRollback.sqlFor("V117"));
                st.execute(DocumentedRollback.sqlFor("V116"));
                st.execute(DocumentedRollback.sqlFor("V115"));
                st.execute(DocumentedRollback.sqlFor("V91"));
                st.execute(DocumentedRollback.sqlFor("V87"));
                st.execute(DocumentedRollback.sqlFor("V76"));
                st.execute(DocumentedRollback.sqlFor("V45"));
                st.executeUpdate("""
                        INSERT INTO productos (url, sitio, nombre, precio, rubro)
                        VALUES ('%s', 'Inpro', 'Silla Ergonómica Pro', 999990, 'oficina')
                        """.formatted(INPRO_URL));
                assertThat(sitioKeyDe(st, INPRO_URL))
                        .as("la columna generada resuelve a la fila de sitio que V27 sembro")
                        .isEqualTo("inpro");

                st.execute(DocumentedRollback.sqlFor("V44"));
                st.execute(DocumentedRollback.sqlFor("V43"));
                st.execute(DocumentedRollback.sqlFor("V30"));
                st.execute(DocumentedRollback.sqlFor("V28"));

                assertThatThrownBy(() -> st.execute(DocumentedRollback.sqlFor("V27")))
                        .as("angostar el dominio con una fila plataforma='inpro' viva no puede pasar en silencio")
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("sitio_plataforma_check");
            } finally {
                c.rollback();
            }
        }
    }

    private static List<String> domainOf(Statement st, String tabla, String constraint) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                        + "WHERE conrelid = '" + tabla + "'::regclass AND conname = '" + constraint + "'")) {
            assertThat(rs.next()).as("%s existe en %s", constraint, tabla).isTrue();
            String def = rs.getString(1);
            List<String> values = new ArrayList<>();
            Matcher m = Pattern.compile("'([a-z0-9]+)'").matcher(def);
            while (m.find()) values.add(m.group(1));
            return values;
        }
    }

    private static String sitioKeyDe(Statement st, String url) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT sitio_key FROM productos WHERE url = '" + url + "'")) {
            assertThat(rs.next()).as("el producto insertado existe").isTrue();
            return rs.getString(1);
        }
    }

    private static List<String> sitioKeys(Statement st) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT sitio_key FROM sitio")) {
            List<String> keys = new ArrayList<>();
            while (rs.next()) keys.add(rs.getString(1));
            return keys;
        }
    }
}

package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Site")
@Story("V24 rollback narrows the plataforma domain back to 9 values, seed-first, after V27")
@DisplayName("V24 migration — the documented rollback actually runs")
class V24RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back deletes the qloud/oscommerce seed rows then narrows the CHECK to 9 values")
    void rollbackDeletesSeedThenNarrowsCheck() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                assertThat(checkDomain(st)).containsExactlyInAnyOrder(
                        "tiendanube", "shopify", "vtex", "vaypol", "woocommerce",
                        "monkyforce", "maximus", "fullh4rd", "compragamer",
                        "qloud", "oscommerce", "inpro", "morashop", "prestashop", "gamerfactory", "ambiancedeco", "hadriatica",
                        "kevingston", "magento", "sfcc", "odoo", "empretienda", "flint");
                assertThat(sitioKeys(st)).contains("rockethard", "venex");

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
                st.execute(DocumentedRollback.sqlFor("V46"));
                st.execute(DocumentedRollback.sqlFor("V45"));
                st.execute(DocumentedRollback.sqlFor("V44"));
                st.execute(DocumentedRollback.sqlFor("V43"));
                st.execute(DocumentedRollback.sqlFor("V30"));
                st.execute(DocumentedRollback.sqlFor("V28"));
                st.execute(DocumentedRollback.sqlFor("V27"));
                st.execute(rollbackSql());

                assertThat(checkDomain(st)).containsExactlyInAnyOrder(
                        "tiendanube", "shopify", "vtex", "vaypol", "woocommerce",
                        "monkyforce", "maximus", "fullh4rd", "compragamer");
                assertThat(sitioKeys(st))
                        .as("rockethard/venex tenian 0 productos (nunca scrapeados) -> el NOT EXISTS los deja borrar")
                        .doesNotContain("rockethard", "venex");
            } finally {
                c.rollback();
            }
        }
    }

    private static java.util.List<String> checkDomain(Statement st) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint "
                        + "WHERE conrelid = 'sitio'::regclass AND conname = 'sitio_plataforma_check'")) {
            assertThat(rs.next()).as("sitio_plataforma_check existe").isTrue();
            String def = rs.getString(1);
            java.util.List<String> values = new java.util.ArrayList<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("'([a-z0-9]+)'").matcher(def);
            while (m.find()) values.add(m.group(1));
            return values;
        }
    }

    private static java.util.List<String> sitioKeys(Statement st) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT sitio_key FROM sitio")) {
            java.util.List<String> keys = new java.util.ArrayList<>();
            while (rs.next()) keys.add(rs.getString(1));
            return keys;
        }
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V24");
    }
}

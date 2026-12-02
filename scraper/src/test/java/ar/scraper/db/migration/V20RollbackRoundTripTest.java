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
@Feature("Site registry")
@Story("V20 rollback restores sitios_dinamicos.plataforma")
@DisplayName("V20 migration — the documented rollback actually runs")
class V20RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back restores the plataforma column, backfilled from sitio")
    void rollbackRestoresPlataformaColumn() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                assertThat(columnExists(st, "sitios_dinamicos", "plataforma")).isFalse();

                st.execute("""
                    INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen)
                    VALUES ('RollbackSite', 'rollbacksite', 'shopify', false, NULL, 'dinamico')
                    """);
                st.execute("""
                    INSERT INTO sitios_dinamicos (nombre, url, created_at)
                    VALUES ('RollbackSite', 'https://rollbacksite.example', now())
                    """);

                st.execute(rollbackSql());

                assertThat(columnExists(st, "sitios_dinamicos", "plataforma")).isTrue();
                assertThat(valor(st,
                        "SELECT plataforma FROM sitios_dinamicos WHERE nombre = 'RollbackSite'"))
                        .isEqualTo("shopify");
            } finally {
                c.rollback();
            }
        }
    }

    private static String valor(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as("query returned a row: %s", sql).isTrue();
            return rs.getString(1);
        }
    }

    private static boolean columnExists(Statement st, String tabla, String columna) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT column_name FROM information_schema.columns "
                + "WHERE table_schema='public' AND table_name='" + tabla + "' "
                + "AND column_name='" + columna + "'")) {
            return rs.next();
        }
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V20");
    }
}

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
@Story("V22 rollback restores marca_premium with its V5 type and default")
@DisplayName("V22 migration — the documented rollback actually runs")
class V22RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back brings marca_premium back as boolean DEFAULT false")
    void rollbackRestoresMarcaPremiumColumn() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                assertThat(columnExists(st, "productos", "marca_premium"))
                        .as("V22 already dropped the column before this test runs")
                        .isFalse();

                st.execute(rollbackSql());

                assertThat(columnExists(st, "productos", "marca_premium")).isTrue();
                assertThat(dataTypeOf(st, "productos", "marca_premium"))
                        .as("restored with V5's type, not the pre-V5 integer")
                        .isEqualTo("boolean");
                assertThat(defaultOf(st, "productos", "marca_premium"))
                        .as("restored with V5's default")
                        .contains("false");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("sitio.es_premium still holds the authoritative premium flag")
    void premiumFlagSurvivesInSitio() throws Exception {
        try (Connection c = dataSource().getConnection();
             Statement st = c.createStatement()) {
            assertThat(columnExists(st, "sitio", "es_premium")).isTrue();

            try (ResultSet rs = st.executeQuery(
                    "SELECT count(*) FROM sitio WHERE es_premium")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1))
                        .as("the seed marks at least one premium site (SITIOS_PREMIUM)")
                        .isGreaterThanOrEqualTo(1);
            }
        }
    }

    private static boolean columnExists(Statement st, String tabla, String columna) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema='public' AND table_name='" + tabla
                        + "' AND column_name='" + columna + "'")) {
            return rs.next();
        }
    }

    private static String dataTypeOf(Statement st, String tabla, String columna) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT data_type FROM information_schema.columns "
                        + "WHERE table_schema='public' AND table_name='" + tabla
                        + "' AND column_name='" + columna + "'")) {
            assertThat(rs.next()).as("%s.%s present", tabla, columna).isTrue();
            return rs.getString(1);
        }
    }

    private static String defaultOf(Statement st, String tabla, String columna) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT column_default FROM information_schema.columns "
                        + "WHERE table_schema='public' AND table_name='" + tabla
                        + "' AND column_name='" + columna + "'")) {
            assertThat(rs.next()).as("%s.%s present", tabla, columna).isTrue();
            return String.valueOf(rs.getString(1));
        }
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V22");
    }
}

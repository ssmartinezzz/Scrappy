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
@Story("V23 rollback drops the productos.sitio FK and leaves the rows alone")
@DisplayName("V23 migration — the documented rollback actually runs")
class V23RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back drops fk_productos_sitio without touching sitio's rows")
    void rollbackDropsTheForeignKey() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                assertThat(constraintExists(st, "fk_productos_sitio")).isTrue();
                int sitiosAntes = contarSitios(st);

                st.execute(rollbackSql());

                assertThat(constraintExists(st, "fk_productos_sitio")).isFalse();
                assertThat(contarSitios(st))
                        .as("el rollback suelta la restricción, no borra identidades de sitio observadas")
                        .isEqualTo(sitiosAntes);
            } finally {
                c.rollback();
            }
        }
    }

    private static boolean constraintExists(Statement st, String constraintName) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT constraint_name FROM information_schema.table_constraints "
                        + "WHERE table_schema='public' AND constraint_name='" + constraintName + "'")) {
            return rs.next();
        }
    }

    private static int contarSitios(Statement st) throws Exception {
        try (ResultSet rs = st.executeQuery("SELECT count(*) FROM sitio")) {
            assertThat(rs.next()).isTrue();
            return rs.getInt(1);
        }
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V23");
    }
}

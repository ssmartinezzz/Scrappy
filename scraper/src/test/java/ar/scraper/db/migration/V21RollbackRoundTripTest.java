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
@Feature("Brand")
@Story("V21 rollback drops the marca table and its FK cleanly")
@DisplayName("V21 migration — the documented rollback actually runs")
class V21RollbackRoundTripTest extends PostgresTestBase {

    @Test
    @DisplayName("Rolling back drops the FK and the marca table without touching productos")
    void rollbackDropsMarcaTableAndFk() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                assertThat(tableExists(st, "marca")).isTrue();
                assertThat(constraintExists(st, "fk_productos_marca")).isTrue();

                st.execute(rollbackSql());

                assertThat(tableExists(st, "marca")).isFalse();
                assertThat(constraintExists(st, "fk_productos_marca")).isFalse();
                assertThat(tableExists(st, "productos")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    private static boolean tableExists(Statement st, String tabla) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema='public' AND table_name='" + tabla + "'")) {
            return rs.next();
        }
    }

    private static boolean constraintExists(Statement st, String constraintName) throws Exception {
        try (ResultSet rs = st.executeQuery(
                "SELECT constraint_name FROM information_schema.table_constraints "
                        + "WHERE table_schema='public' AND constraint_name='" + constraintName + "'")) {
            return rs.next();
        }
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V21");
    }
}

package ar.scraper.db.support;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class FaultInjection implements AutoCloseable {

    private final DataSource dataSource;
    private final String table;

    private FaultInjection(DataSource dataSource, String table) {
        this.dataSource = dataSource;
        this.table = table;
    }

    public static FaultInjection raiseOn(DataSource dataSource, String table, String event, String when)
            throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.execute("""
                    CREATE OR REPLACE FUNCTION test_injected_fault() RETURNS trigger AS $$
                    BEGIN RAISE EXCEPTION 'injected fault'; END $$ LANGUAGE plpgsql""");
            st.execute("CREATE TRIGGER test_injected_fault BEFORE " + event + " ON " + table
                    + " FOR EACH ROW " + (when == null ? "" : "WHEN (" + when + ") ")
                    + "EXECUTE FUNCTION test_injected_fault()");
        }
        return new FaultInjection(dataSource, table);
    }

    public static FaultInjection skipOn(DataSource dataSource, String table, String event, String when)
            throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.execute("""
                    CREATE OR REPLACE FUNCTION test_skipped_write() RETURNS trigger AS $$
                    BEGIN RETURN NULL; END $$ LANGUAGE plpgsql""");
            st.execute("CREATE TRIGGER test_injected_fault BEFORE " + event + " ON " + table
                    + " FOR EACH ROW " + (when == null ? "" : "WHEN (" + when + ") ")
                    + "EXECUTE FUNCTION test_skipped_write()");
        }
        return new FaultInjection(dataSource, table);
    }

    @Override
    public void close() throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.execute("DROP TRIGGER IF EXISTS test_injected_fault ON " + table);
        }
    }
}

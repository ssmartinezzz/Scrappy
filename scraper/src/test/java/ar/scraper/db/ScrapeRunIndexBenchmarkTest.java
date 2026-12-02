package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import com.zaxxer.hikari.HikariDataSource;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Reader isolation")
@Story("D1 — measure the touched_at bound before indexing it")
@DisplayName("touched_at bound — three-arm benchmark (D1)")
class ScrapeRunIndexBenchmarkTest extends PostgresTestBase {

    private static final Logger LOG = LoggerFactory.getLogger(ScrapeRunIndexBenchmarkTest.class);

    private static final int FILAS      = 20_000;
    private static final int PCT_TOCADO = 60;
    private static final int WARMUP     = 50;
    private static final int MEDIDAS    = 200;

    private static final Instant CORTE = Instant.parse("2026-08-25T12:00:00Z");

    private HikariDataSource pool;

    @BeforeEach
    void abrirPool() {
        pool = pooledDataSource();
    }

    @AfterEach
    void cerrarPool() {
        if (pool != null) pool.close();
    }

    @Test
    @DisplayName("three arms: unbounded, bounded unindexed, bounded indexed")
    void medirLasTresRamas() throws Exception {
        sembrar();

        assertThat(contar("touched_at >= ?", CORTE))
                .as("the seeded distribution is the point: a bound that excludes "
                    + "almost nothing measures nothing")
                .isBetween((int) (FILAS * 0.5), (int) (FILAS * 0.7));

        double sinCota    = medir(SQL_SIN_COTA, false);
        double conCota    = medir(SQL_CON_COTA, true);

        crearIndice();
        double conIndice  = medir(SQL_CON_COTA, true);
        String plan       = explicar();
        boolean planUsaIndice = plan.contains("idx_prod_touched_at");
        borrarIndice();

        double sobrecostoPct = ((conCota - sinCota) / sinCota) * 100.0;
        boolean elIndiceRecupera = conIndice < conCota;

        LOG.info("""

                ┌─ D1 · cota touched_at ─ {} filas, {}% tocadas, {} warmup + {} medidas ─┐
                │ sin cota            p50 = {} ms
                │ con cota, sin índice p50 = {} ms   ({}% vs. sin cota)
                │ con cota, con índice p50 = {} ms   (¿recupera? {})
                │ ¿el planner elige el índice? {}
                └─ decisión: {} ─┘
                """,
                FILAS, PCT_TOCADO, WARMUP, MEDIDAS,
                fmt(sinCota), fmt(conCota), fmt(sobrecostoPct), fmt(conIndice),
                elIndiceRecupera, planUsaIndice,
                decision(sobrecostoPct, elIndiceRecupera, planUsaIndice));
        LOG.info("EXPLAIN (ANALYZE, BUFFERS) con índice presente:\n{}", plan);

        assertThat(conCota)
                .as("the bound rides an existing scan; if it ever costs 3x, D1's "
                    + "premise is wrong and the decision must be revisited")
                .isLessThan(sinCota * 3);

        assertThat(sobrecostoPct > 10.0 && elIndiceRecupera && planUsaIndice)
                .as("V29 ships WITHOUT an index on touched_at. All three conditions "
                    + "must hold to justify one; measured: +%s%%, recovers=%s, "
                    + "planner picks it=%s", fmt(sobrecostoPct), elIndiceRecupera, planUsaIndice)
                .isFalse();
    }

    private static final String SQL_SIN_COTA = """
        SELECT url, nombre, precio FROM productos
         WHERE activo AND precio BETWEEN 1000 AND 400000
         ORDER BY precio DESC LIMIT 60
        """;

    private static final String SQL_CON_COTA = """
        SELECT url, nombre, precio FROM productos
         WHERE activo AND precio BETWEEN 1000 AND 400000 AND touched_at < ?
         ORDER BY precio DESC LIMIT 60
        """;

    private double medir(String sql, boolean conCota) throws Exception {
        for (int i = 0; i < WARMUP; i++) correr(sql, conCota);

        List<Long> nanos = new ArrayList<>(MEDIDAS);
        for (int i = 0; i < MEDIDAS; i++) {
            long t0 = System.nanoTime();
            correr(sql, conCota);
            nanos.add(System.nanoTime() - t0);
        }
        nanos.sort(null);
        long p50 = nanos.get(nanos.size() / 2);
        long p95 = nanos.get((int) (nanos.size() * 0.95));
        LOG.debug("  p50={} ms  p95={} ms", fmt(p50 / 1e6), fmt(p95 / 1e6));
        return p50 / 1e6;
    }

    private void correr(String sql, boolean conCota) throws Exception {
        try (Connection c = pool.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (conCota) ps.setObject(1, CORTE.atOffset(ZoneOffset.UTC));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rs.getString(1);
            }
        }
    }

    private String explicar() throws Exception {
        StringBuilder sb = new StringBuilder();
        try (Connection c = pool.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "EXPLAIN (ANALYZE, BUFFERS) " + SQL_CON_COTA)) {
            ps.setObject(1, CORTE.atOffset(ZoneOffset.UTC));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) sb.append(rs.getString(1)).append('\n');
            }
        }
        return sb.toString();
    }

    private void sembrar() throws Exception {
        try (Connection c = pool.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO productos (url, sitio, nombre, precio, activo, touched_at, created_at)
                    VALUES (?, 'Freres', ?, ?, true, ?, ?)
                    """)) {
                OffsetDateTime viejo  = CORTE.minusSeconds(3600).atOffset(ZoneOffset.UTC);
                OffsetDateTime nuevo  = CORTE.plusSeconds(60).atOffset(ZoneOffset.UTC);
                for (int i = 0; i < FILAS; i++) {
                    OffsetDateTime touched = (i % 100) < PCT_TOCADO ? nuevo : viejo;
                    ps.setString(1, "https://bench.test/p" + i);
                    ps.setString(2, "producto de benchmark " + i);
                    ps.setDouble(3, 1000 + (i % 390_000));
                    ps.setObject(4, touched);
                    ps.setObject(5, touched);
                    ps.addBatch();
                    if (i % 2000 == 0) ps.executeBatch();
                }
                ps.executeBatch();
            }
            c.commit();
            try (Statement st = c.createStatement()) {
                st.execute("ANALYZE productos");
            }
        }
    }

    private void crearIndice() throws Exception {
        ejecutar("CREATE INDEX idx_prod_touched_at ON productos (touched_at)");
        ejecutar("ANALYZE productos");
    }

    private void borrarIndice() throws Exception {
        ejecutar("DROP INDEX IF EXISTS idx_prod_touched_at");
    }

    private void ejecutar(String sql) throws Exception {
        try (Connection c = pool.getConnection(); Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    private int contar(String where, Instant valor) throws Exception {
        try (Connection c = pool.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT count(*) FROM productos WHERE " + where)) {
            ps.setObject(1, valor.atOffset(ZoneOffset.UTC));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    private static String decision(double sobrecostoPct, boolean recupera, boolean planner) {
        return (sobrecostoPct > 10.0 && recupera && planner)
                ? "AGREGAR el índice — las tres condiciones se cumplen"
                : "SIN índice — no se cumplen las tres condiciones";
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.ROOT, "%.3f", d);
    }
}

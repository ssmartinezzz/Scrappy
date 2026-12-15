package ar.scraper.db.support;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;

public abstract class PostgresTestBase {

    private static final Logger LOG = LoggerFactory.getLogger(PostgresTestBase.class);

    private static volatile DataSource sharedDataSource;
    private static volatile String unavailableReason;
    private static final Object LOCK = new Object();

    protected DataSource dataSource() {
        return sharedDataSource;
    }

    protected static com.zaxxer.hikari.HikariDataSource pooledDataSource() {
        SimpleDriverDataSource simple = (SimpleDriverDataSource) sharedDataSource;
        com.zaxxer.hikari.HikariConfig cfg = new com.zaxxer.hikari.HikariConfig();
        cfg.setJdbcUrl(simple.getUrl());
        cfg.setUsername(simple.getUsername());
        cfg.setPassword(simple.getPassword());
        cfg.setMaximumPoolSize(10);
        cfg.setPoolName("benchmark");
        return new com.zaxxer.hikari.HikariDataSource(cfg);
    }

    @BeforeEach
    void postgresTestBaseSetUp() throws Exception {
        DataSource ds = resolveDataSource();
        truncateAll(ds);
    }

    private static DataSource resolveDataSource() {
        if (sharedDataSource != null) {
            return sharedDataSource;
        }
        synchronized (LOCK) {
            if (sharedDataSource != null) {
                return sharedDataSource;
            }
            if (unavailableReason != null) {
                skipOrFail(unavailableReason);
            }
            Throwable dockerFailure;
            try {
                sharedDataSource = startTestcontainers();
                return sharedDataSource;
            } catch (Throwable failure) {
                dockerFailure = failure;
                LOG.warn("Testcontainers Postgres unavailable, falling back to portable-local: {}", failure.toString());
            }
            Path portableHome = findPortableHome();
            if (portableHome != null) {
                try {
                    sharedDataSource = startPortableLocal(portableHome);
                    return sharedDataSource;
                } catch (Exception portableFailure) {
                    unavailableReason = describeUnavailable(dockerFailure, portableFailure);
                    skipOrFail(unavailableReason);
                }
            }
            unavailableReason = describeUnavailable(dockerFailure, null);
            skipOrFail(unavailableReason);
            return null;
        }
    }

    static boolean requireDb() {
        return "true".equalsIgnoreCase(System.getProperty("scraper.test.requireDb", "false"));
    }

    static String describeUnavailable(Throwable dockerFailure, Throwable portableFailure) {
        StringBuilder reason = new StringBuilder("Postgres test seam unavailable: Docker daemon check failed (")
                .append(dockerFailure)
                .append(")");
        if (portableFailure != null) {
            reason.append(" AND portable-local start failed (").append(portableFailure).append(")");
        } else {
            reason.append(" and no portable Postgres found under _tools/pgsql (run INSTALAR_Y_CORRER.bat / "
                    + "Ejecutar_instalar.sh once, or set SCRAPER_TEST_PGSQL_HOME)");
        }
        return reason.toString();
    }

    private static void skipOrFail(String reason) {
        if (requireDb()) {
            throw new IllegalStateException(reason);
        }
        Assumptions.assumeTrue(false, reason);
    }

    private static DataSource startTestcontainers() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            throw new IllegalStateException("Docker not available");
        }
        PostgreSQLContainer container = new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"))
                .withDatabaseName("scraper_test")
                .withUsername("scraper_test")
                .withPassword("scraper_test");
        container.start();

        SimpleDriverDataSource ds = new SimpleDriverDataSource();
        ds.setDriverClass(org.postgresql.Driver.class);
        ds.setUrl(container.getJdbcUrl());
        ds.setUsername(container.getUsername());
        ds.setPassword(container.getPassword());

        migrate(ds);
        return ds;
    }

    private static DataSource startPortableLocal(Path pgsqlHome) throws Exception {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String ext = windows ? ".exe" : "";
        Path bin = pgsqlHome.resolve("bin");
        Path initdb = bin.resolve("initdb" + ext);
        Path pgCtl = bin.resolve("pg_ctl" + ext);
        Path createdb = bin.resolve("createdb" + ext);
        if (!Files.isRegularFile(initdb) || !Files.isRegularFile(pgCtl) || !Files.isRegularFile(createdb)) {
            throw new IllegalStateException("Missing initdb/pg_ctl/createdb under " + bin);
        }

        Path dataDir = Files.createTempDirectory("scraper-test-pgdata-");
        int port = findFreePort();

        run(initdb.toString(), "-D", dataDir.toString(), "-U", "postgres", "-A", "trust",
                "--locale=C", "-E", "UTF8");

        run(pgCtl.toString(), "-D", dataDir.toString(),
                "-o", "-p " + port + " -c listen_addresses=127.0.0.1 -c unix_socket_directories=",
                "-l", dataDir.resolve("server.log").toString(), "-w", "start");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                run(pgCtl.toString(), "-D", dataDir.toString(), "-w", "-m", "fast", "stop");
            } catch (Exception ignored) {
            }
            deleteRecursive(dataDir);
        }));

        run(createdb.toString(), "-h", "127.0.0.1", "-p", String.valueOf(port), "-U", "postgres",
                "scraper_test");

        SimpleDriverDataSource ds = new SimpleDriverDataSource();
        ds.setDriverClass(org.postgresql.Driver.class);
        ds.setUrl("jdbc:postgresql://127.0.0.1:" + port + "/scraper_test");
        ds.setUsername("postgres");
        ds.setPassword("");

        migrate(ds);
        return ds;
    }

    private static void run(String... command) throws Exception {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!p.waitFor(60, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            throw new IllegalStateException("Timed out running: " + String.join(" ", command));
        }
        if (p.exitValue() != 0) {
            String output = new String(p.getInputStream().readAllBytes());
            throw new IllegalStateException("Command failed (" + p.exitValue() + "): "
                    + String.join(" ", command) + "\n" + output);
        }
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    private static void deleteRecursive(Path dir) {
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static Path findPortableHome() {
        String override = System.getenv("SCRAPER_TEST_PGSQL_HOME");
        if (override != null && Files.isDirectory(Path.of(override))) {
            return Path.of(override);
        }
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            Path candidate = dir.resolve("_tools").resolve("pgsql");
            if (Files.isDirectory(candidate.resolve("bin"))) {
                return candidate;
            }
            dir = dir.getParent();
        }
        return null;
    }

    private static void migrate(DataSource ds) {
        Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    private static void truncateAll(DataSource ds) throws Exception {
        try (var c = ds.getConnection(); var st = c.createStatement()) {
            st.execute("""
                TRUNCATE TABLE
                    precios_externos, productos, sitio_categoria, producto_talle, producto_badge,
                    image_embeddings, precio_historico,
                    ml_output, sitios_dinamicos, categoria_stats, favoritos,
                    outfit_feedback_item, categoria_dismiss,
                    financiacion_presets, saved_outfits, cron_executions, cron_jobs,
                    agent_reclassify_audit,
                    -- scrape-run-persistence-and-resume (V29). `scrape_run_site`
                    -- would go with its run by CASCADE, but it is named anyway:
                    -- this list is hand-maintained, and an omission here does not
                    -- fail — it leaks residue into an unrelated test and reads as
                    -- a bug somewhere else entirely.
                    scrape_run_site, scrape_run,
                    -- user-accounts-and-roles (V26). `rol` is deliberately absent:
                    -- it is seed data the migration itself inserts, not test
                    -- residue, and truncating it would leave the schema with no
                    -- role vocabulary for any later test to grant.
                    usuario, usuario_rol, refresh_token, password_reset_token,
                    -- indices-service (V33). `indice` is deliberately absent for the
                    -- same reason as `rol`: it is seed data the migration itself
                    -- inserts (IPC/USD_OFICIAL), not test residue.
                    indice_valor,
                    -- saved-pcs-armadores (V34). `saved_pc_item` is deliberately
                    -- absent: it cascades from `saved_pcs`.
                    saved_pcs,
                    -- pc-builder-gama (V35). `gama` is deliberately absent, same
                    -- reason as `rol`/`indice`: it is seed data the migration
                    -- itself inserts (ECONOMICA/MEDIA/ALTA), not test residue.
                    -- T5's six lookups (`socket`, `ddr`, `form_factor`,
                    -- `tipo_memoria`, `certificacion`, `tipo_almacenamiento`) are
                    -- absent for the same reason — seeded vocabulary, not residue.
                    -- catalog-facets-perf (V40). `catalog_version` is deliberately
                    -- absent, same reason as `rol`/`indice`/`gama`: its one row is
                    -- seed data the migration itself inserts, not test residue —
                    -- truncating it would leave the cache with no version row
                    -- ("do not cache", by design) instead of a fresh one. It still
                    -- cannot go stale across THIS truncate: productos/producto_talle/
                    -- producto_badge are in the list above, and V40's AFTER TRUNCATE
                    -- triggers bump catalog_version for each of them, so a caching
                    -- decorator bean shared across tests in the same Spring context
                    -- sees a version strictly higher than anything it cached before —
                    -- a hit needs an EQUAL version, and the sequence never repeats.
                    preferencia_armador,
                    producto_attr_cpu, producto_attr_motherboard, producto_attr_ram, producto_attr_gpu,
                    producto_attr_fuente, producto_attr_gabinete, producto_attr_cooler,
                    producto_attr_cooler_socket, producto_attr_almacenamiento, producto_attr_minipc,
                    producto_attr_suplemento, producto_attr_perfume, producto_attr_desodorante,
                    producto_attr_calzado, producto_attr_juguete,
                    producto_attr_celular, producto_attr_televisor, producto_attr_heladera,
                    producto_attr_lavarropas, producto_attr_electro,
                    producto_attr_colchon, producto_attr_pintura, producto_attr_iluminacion,
                    producto_visual,
                    -- price-drop-email-alerts (V49). It cascades from `usuario` and
                    -- `productos`, but is named: this list is hand-maintained.
                    notificacion_precio,
                    -- financiacion-promos (V101). `medio_pago` is deliberately absent, same
                    -- reason as `rol`/`indice`: the migration seeds it. The link table
                    -- cascades from promo_financiacion/productos, but is named.
                    promo_financiacion_producto, promo_financiacion,
                    recomendacion_evento,
                    -- segmento (V171). `segmento_cubeta` is deliberately absent: the migration seeds it, like `rol`/`indice`.
                    segmento,
                    -- segmento-precio-stats (V173). References segmento, so CASCADE would reach it; named because the list is hand-maintained.
                    segmento_precio_stats,
                    -- tipo-producto (V176). productos.tipo_producto_id references it, so CASCADE would reach it; named because the list is hand-maintained.
                    tipo_producto
                RESTART IDENTITY CASCADE
                """);
        }
    }
}

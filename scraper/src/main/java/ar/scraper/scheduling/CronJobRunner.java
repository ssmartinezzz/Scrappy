package ar.scraper.scheduling;

import ar.scraper.scrape.ScrapeControlPort;
import ar.scraper.scrape.ScraperStatus;
import ar.scraper.scrape.StatusEvent;
import ar.scraper.scrape.StatusEvents;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class CronJobRunner {

    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(CronJobRunner.class);
    private static final String RUN_LOGGER = "ar.scraper.run";
    private static final int KEEP_EXECUTIONS = 50;
    private static final long RECHECK_INTERVAL_MS = 60_000L;
    private static final long MAX_WAIT_MS = 2L * 60 * 60 * 1000;
    private static final DateTimeFormatter ISO_SECONDS = CronJobService.ISO_SECONDS;

    private final ScrapeControlPort scrape;
    private final CronPort db;
    private final Clock clock;
    private final RunLogCapture logCapture;
    private final StatusEvents bus;
    private final long recheckIntervalMs;

    public CronJobRunner(ScrapeControlPort scrape, CronPort db, Clock clock) {
        this(scrape, db, clock, RunLogCapture.NONE);
    }

    public CronJobRunner(ScrapeControlPort scrape, CronPort db, Clock clock, RunLogCapture logCapture) {
        this(scrape, db, clock, logCapture, StatusEvents.NONE);
    }

    public CronJobRunner(ScrapeControlPort scrape, CronPort db, Clock clock, RunLogCapture logCapture,
                         StatusEvents bus) {
        this(scrape, db, clock, logCapture, bus, RECHECK_INTERVAL_MS);
    }

    CronJobRunner(ScrapeControlPort scrape, CronPort db, Clock clock, RunLogCapture logCapture,
                  StatusEvents bus, long recheckIntervalMs) {
        this.scrape = scrape;
        this.db = db;
        this.clock = clock;
        this.logCapture = logCapture;
        this.bus = bus;
        this.recheckIntervalMs = recheckIntervalMs;
    }

    public boolean isScraperBusy() {
        return scrape.estado() == ScraperStatus.RUNNING;
    }

    public void runJob(CronJob job) {
        String now = LocalDateTime.now(clock).format(ISO_SECONDS);

        if (scrape.estado() == ScraperStatus.RUNNING) {
            db.insertCronExecution(job.id(), now, "skipped", "scraper busy");
            db.touchLastRunAt(job.id(), now);
            db.pruneCronExecutions(job.id(), KEEP_EXECUTIONS);
            LOG.info("[CRON] Job {} ({}) saltado — ya hay un scraping en curso", job.id(), job.name());
            return;
        }

        long execId = db.insertCronExecution(job.id(), now, "running", null);
        db.touchLastRunAt(job.id(), now);

        RunLogCapture.Handle capture = logCapture.start(RUN_LOGGER);

        double prevMin = scrape.precioMinimo();
        double prevMax = scrape.precioMaximo();
        long startMillis = clock.millis();

        String status;
        String skippedReason = null;
        try {
            scrape.aplicarBandaDePrecio(job.precioMin(), job.precioMax());
            scrape.usarGpu(job.useGpu());

            Set<String> seleccion = (job.sitios() == null || job.sitios().isEmpty())
                    ? null : new HashSet<>(job.sitios());

            boolean started = scrape.iniciar(seleccion, job.forceRetrain());
            if (!started) {
                status = "skipped";
                skippedReason = "el scraper ganó la carrera antes de iniciar";
            } else {
                status = awaitTerminal();
            }
        } catch (Exception e) {
            status = "error";
            skippedReason = "excepción: " + e.getMessage();
            LOG.warn("[CRON] Job {} ({}) terminó con excepción: {}", job.id(), job.name(), e.getMessage());
        } finally {
            scrape.aplicarBandaDePrecio(prevMin, prevMax);
            scrape.usarGpu(true);
            capture.close();
        }

        String finishedAt = LocalDateTime.now(clock).format(ISO_SECONDS);
        int durationMs = (int) (clock.millis() - startMillis);
        String logOutput = capture.lines();
        db.updateCronExecution(execId, finishedAt, status, skippedReason, logOutput, durationMs);
        db.pruneCronExecutions(job.id(), KEEP_EXECUTIONS);
    }

    private String awaitTerminal() {
        CompletableFuture<ScraperStatus> terminal = new CompletableFuture<>();
        try (StatusEvents.Subscription ignored = bus.subscribe(event -> {
            if (event instanceof StatusEvent.ScrapeStatus s && s.status() != ScraperStatus.RUNNING) {
                terminal.complete(s.status());
            }
        })) {
            ScraperStatus actual = scrape.estado();
            if (actual != ScraperStatus.RUNNING) return resultOf(actual);

            long deadline = clock.millis() + MAX_WAIT_MS;
            while (true) {
                long remaining = deadline - clock.millis();
                if (remaining <= 0) {
                    LOG.warn("[CRON] Timeout esperando fin de scraping tras {} ms", MAX_WAIT_MS);
                    return "error";
                }
                try {
                    return resultOf(terminal.get(Math.min(remaining, recheckIntervalMs), TimeUnit.MILLISECONDS));
                } catch (TimeoutException quiet) {
                    actual = scrape.estado();
                    if (actual != ScraperStatus.RUNNING) return resultOf(actual);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return "error";
                } catch (ExecutionException never) {
                    return "error";
                }
            }
        }
    }

    private static String resultOf(ScraperStatus terminal) {
        return terminal == ScraperStatus.ERROR ? "error" : "success";
    }
}

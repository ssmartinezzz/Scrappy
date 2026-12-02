package ar.scraper.scheduling;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class CronJobService {

    private static final Logger LOG = LoggerFactory.getLogger(CronJobService.class);

    static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final CronPort db;
    private final CronJobRunner runner;
    private final Clock clock;
    private final CronSchedule schedule;

    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public String computeNextRun(String cronExpr, ZonedDateTime from) {
        ZonedDateTime next = schedule.nextRun(cronExpr, from);
        return next != null ? next.toLocalDateTime().format(ISO_SECONDS) : null;
    }

    public boolean isValidCronExpr(String cronExpr) {
        return schedule.isValid(cronExpr);
    }

    public long createJob(String name, double precioMin, double precioMax, List<String> sitios,
            boolean forceRetrain, boolean useGpu, String cronExpr, boolean enabled) {
        String nextRunAt = enabled ? computeNextRun(cronExpr, ZonedDateTime.now(clock)) : null;
        return db.insertCronJob(name, precioMin, precioMax, sitios, forceRetrain, useGpu,
                cronExpr, enabled, nextRunAt);
    }

    public boolean updateJob(long id, String name, double precioMin, double precioMax, List<String> sitios,
            boolean forceRetrain, boolean useGpu, String cronExpr, boolean enabled) {
        String nextRunAt = enabled ? computeNextRun(cronExpr, ZonedDateTime.now(clock)) : null;
        return db.updateCronJob(id, name, precioMin, precioMax, sitios, forceRetrain, useGpu,
                cronExpr, enabled, nextRunAt);
    }

    public void tick() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        for (CronJob job : dueJobs(db.listCronJobs(), now)) {
            if (!inFlight.add(job.id())) continue;
            dispatchAsync(job);
        }
    }

    private void dispatchAsync(CronJob job) {
        Thread.ofVirtual().start(() -> {
            try {
                runner.runJob(job);
            } catch (Exception e) {
                LOG.warn("[CRON] Job {} ({}) falló: {}", job.id(), job.name(), e.getMessage());
            } finally {
                db.updateNextRunAt(job.id(), computeNextRun(job.cronExpr(), ZonedDateTime.now(clock)));
                inFlight.remove(job.id());
            }
        });
    }

    public enum RunNowResult { NOT_FOUND, BUSY, STARTED }

    public RunNowResult triggerNow(long id) {
        Optional<CronJob> maybeJob = db.getCronJob(id);
        if (maybeJob.isEmpty()) return RunNowResult.NOT_FOUND;
        if (runner.isScraperBusy()) return RunNowResult.BUSY;
        if (!inFlight.add(id)) return RunNowResult.BUSY;

        dispatchAsync(maybeJob.get());
        return RunNowResult.STARTED;
    }

    List<CronJob> dueJobs(List<CronJob> jobs, ZonedDateTime now) {
        ZoneId zone = now.getZone();
        List<CronJob> due = new ArrayList<>();
        for (CronJob job : jobs) {
            if (!job.enabled()) continue;
            if (job.nextRunAt() == null || !parseAsZoned(job.nextRunAt(), zone).isAfter(now)) {
                due.add(job);
            }
        }
        return due;
    }

    private ZonedDateTime parseAsZoned(String iso, ZoneId zone) {
        try {
            return OffsetDateTime.parse(iso).atZoneSameInstant(zone);
        } catch (DateTimeParseException sinOffset) {
            return LocalDateTime.parse(iso).atZone(zone);
        }
    }
}

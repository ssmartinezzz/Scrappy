package ar.scraper.scheduling;

import ar.scraper.scrape.ScrapeControlPort;
import ar.scraper.scrape.ScraperStatus;
import ar.scraper.scrape.StatusEvent;
import ar.scraper.scrape.StatusEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CronJobRunnerEdgesTest {

    private static final long MAX_WAIT_MS = 2L * 60 * 60 * 1000;

    private ScrapeControlPort scrape;
    private CronPort db;

    @BeforeEach
    void setUp() {
        scrape = mock(ScrapeControlPort.class);
        db = mock(CronPort.class);
        when(db.insertCronExecution(anyLong(), anyString(), eq("running"), any())).thenReturn(5L);
        when(scrape.iniciar(any(), anyBoolean())).thenReturn(true);
    }

    private static CronJob job() {
        return new CronJob(1, "Nightly", 0, 0, List.of(), false, true, "0 0 3 * * *", true,
                "2026-07-01T00:00:00", "2026-07-01T00:00:00", null, "2026-07-05T03:00:00");
    }

    /** A clock whose {@code millis()} replays a script and then keeps returning the last value. */
    private static Clock scripted(long... millis) {
        AtomicInteger i = new AtomicInteger();
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.parse("2026-07-05T03:00:00Z");
            }

            @Override
            public long millis() {
                return millis[Math.min(i.getAndIncrement(), millis.length - 1)];
            }
        };
    }

    @Test
    void aSkippedRunStillPrunesTheHistory() {
        when(scrape.estado()).thenReturn(ScraperStatus.RUNNING);

        new CronJobRunner(scrape, db, Clock.systemUTC()).runJob(job());

        verify(db).pruneCronExecutions(1L, 50);
    }

    @Test
    void theCaptureIsClosedAndItsLinesAreStored() {
        when(scrape.estado()).thenReturn(ScraperStatus.IDLE);
        RunLogCapture.Handle handle = mock(RunLogCapture.Handle.class);
        when(handle.lines()).thenReturn("line one\n");
        RunLogCapture capture = n -> handle;

        new CronJobRunner(scrape, db, Clock.systemUTC(), capture).runJob(job());

        verify(handle).close();
        verify(db).updateCronExecution(eq(5L), anyString(), eq("success"), any(), eq("line one\n"), anyInt());
        verify(db).pruneCronExecutions(1L, 50);
    }

    @Test
    void theDurationIsTheClockDifferenceInMillis() {
        when(scrape.estado()).thenReturn(ScraperStatus.IDLE);

        new CronJobRunner(scrape, db, scripted(1_000, 3_500)).runJob(job());

        verify(db).updateCronExecution(eq(5L), anyString(), eq("success"), any(), any(), eq(2_500));
    }

    @Test
    void theWaitEndsTheMomentTheDeadlineIsReached() {
        when(scrape.estado()).thenReturn(ScraperStatus.IDLE, ScraperStatus.RUNNING);
        StatusEvents quiet = new StatusEvents() {
            @Override
            public void publish(StatusEvent event) { }

            @Override
            public Subscription subscribe(Consumer<StatusEvent> listener) {
                return () -> { };
            }
        };
        Clock clock = scripted(0, 100, 100 + MAX_WAIT_MS, 100 + MAX_WAIT_MS + 1);

        new CronJobRunner(scrape, db, clock, RunLogCapture.NONE, quiet, 5).runJob(job());

        verify(db).updateCronExecution(eq(5L), anyString(), eq("error"), any(), any(), anyInt());
        verify(scrape, times(2)).estado();
    }

    @Test
    void anInterruptedWaitRecordsAnErrorAndKeepsTheInterruptFlag() throws Exception {
        when(scrape.estado()).thenReturn(ScraperStatus.IDLE, ScraperStatus.RUNNING);
        CountDownLatch subscribed = new CountDownLatch(1);
        StatusEvents bus = new StatusEvents() {
            @Override
            public void publish(StatusEvent event) { }

            @Override
            public Subscription subscribe(Consumer<StatusEvent> listener) {
                subscribed.countDown();
                return () -> { };
            }
        };
        CronJobRunner runner = new CronJobRunner(scrape, db, Clock.systemUTC(), RunLogCapture.NONE, bus);
        AtomicBoolean flagAfter = new AtomicBoolean();
        Thread t = new Thread(() -> {
            runner.runJob(job());
            flagAfter.set(Thread.currentThread().isInterrupted());
        });
        t.start();
        assertThat(subscribed.await(5, TimeUnit.SECONDS)).isTrue();
        t.interrupt();
        t.join(10_000);

        assertThat(t.isAlive()).isFalse();
        assertThat(flagAfter).isTrue();
        verify(db).updateCronExecution(eq(5L), anyString(), eq("error"), any(), any(), anyInt());
    }
}
